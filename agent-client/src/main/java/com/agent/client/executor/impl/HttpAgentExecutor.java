package com.agent.client.executor.impl;

import com.agent.client.executor.TaskContext;
import com.agent.client.executor.TaskExecutor;
import com.agent.client.executor.TaskResult;
import com.agent.common.util.JsonUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Map;

/**
 * Real HTTP agent using {@link java.net.HttpURLConnection}.
 * <p>
 * Config JSON (optional):
 * <pre>{@code
 * { "executor": "http", "method": "GET", "headers": {"User-Agent": "..."}, "connectTimeout": 5000, "readTimeout": 10000 }
 * }</pre>
 * Falls back to GET with reasonable defaults when no config is provided.
 */
public class HttpAgentExecutor implements TaskExecutor {

    private static final Logger log = LoggerFactory.getLogger(HttpAgentExecutor.class);
    private static final int DEFAULT_CONNECT_TIMEOUT = 5000;
    private static final int DEFAULT_READ_TIMEOUT = 15000;
    private static final int MAX_RESPONSE_SIZE = 5 * 1024 * 1024; // 5 MB

    @Override
    public String type() {
        return "http";
    }

    @Override
    public String name() {
        return "HTTP Agent (HttpURLConnection)";
    }

    @Override
    public TaskResult execute(TaskContext ctx) throws Exception {
        log.info("[{}] Starting HTTP crawl: {}", type(), ctx.targetUrl());

        String method = "GET";
        int connectTimeout = DEFAULT_CONNECT_TIMEOUT;
        int readTimeout = DEFAULT_READ_TIMEOUT;

        // Parse optional config JSON
        if (ctx.config() != null && !ctx.config().isEmpty()) {
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> configMap = JsonUtil.fromJson(ctx.config(), Map.class);
                if (configMap.containsKey("method")) method = (String) configMap.get("method");
                if (configMap.containsKey("connectTimeout")) connectTimeout = ((Number) configMap.get("connectTimeout")).intValue();
                if (configMap.containsKey("readTimeout")) readTimeout = ((Number) configMap.get("readTimeout")).intValue();
            } catch (Exception e) {
                log.warn("[{}] Failed to parse config JSON, using defaults: {}", type(), e.getMessage());
            }
        }

        ctx.sendProgress("Opening connection to " + ctx.targetUrl());
        if (ctx.isCancelled()) return cancelled(ctx);

        URL url = new URL(ctx.targetUrl());
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(connectTimeout);
        conn.setReadTimeout(readTimeout);
        conn.setRequestProperty("User-Agent", "AgentClient/1.0");
        conn.setRequestProperty("Accept", "text/html,application/json,*/*");

        ctx.sendProgress("Connected, reading response...");
        if (ctx.isCancelled()) {
            conn.disconnect();
            return cancelled(ctx);
        }
        conn.connect();

        int responseCode = conn.getResponseCode();
        String responseBody;

        try (InputStream is = (responseCode >= 200 && responseCode < 400)
                ? conn.getInputStream()
                : conn.getErrorStream()) {

            if (is == null) {
                responseBody = "(empty)";
            } else {
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int totalRead = 0, n;
                while ((n = is.read(buf)) != -1) {
                    if (ctx.isCancelled()) {
                        conn.disconnect();
                        return cancelled(ctx);
                    }
                    if (totalRead + n > MAX_RESPONSE_SIZE) {
                        baos.write(buf, 0, MAX_RESPONSE_SIZE - totalRead);
                        break;
                    }
                    baos.write(buf, 0, n);
                    totalRead += n;
                }
                responseBody = baos.toString("UTF-8");
            }
        } finally {
            conn.disconnect();
        }

        String contentType = conn.getContentType();
        long contentLength = conn.getContentLengthLong();

        ctx.sendProgress("Got " + responseCode + ", " + responseBody.length() + " bytes");

        String summary = String.format("HTTP %d | type=%s | size=%d bytes",
                responseCode, contentType != null ? contentType : "unknown", responseBody.length());

        boolean success = responseCode >= 200 && responseCode < 400;

        if (success) {
            log.info("[{}] HTTP crawl success: {} ({} bytes)", type(), ctx.targetUrl(), responseBody.length());
            return TaskResult.success(ctx.taskId(), ctx.executionId(), null,
                    summary, ctx.startTime(), System.currentTimeMillis());
        } else {
            log.warn("[{}] HTTP crawl failed: code={}, url={}", type(), responseCode, ctx.targetUrl());
            return TaskResult.failure(ctx.taskId(), ctx.executionId(), null,
                    "HTTP " + responseCode + ": " + summary, ctx.startTime(), System.currentTimeMillis());
        }
    }

    private TaskResult cancelled(TaskContext ctx) {
        return TaskResult.cancelled(ctx.taskId(), ctx.executionId(), null,
                "HTTP crawl cancelled by server", ctx.startTime(), System.currentTimeMillis());
    }
}
