package com.agent.client.executor.impl;

import com.agent.client.executor.TaskContext;
import com.agent.client.executor.TaskExecutor;
import com.agent.client.executor.TaskResult;
import com.agent.common.util.JsonUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;
import java.util.stream.Collectors;

/**
 * HTML parsing agent using Jsoup.
 * <p>
 * Downloads a page, extracts structured data using CSS selectors defined in config.
 * <p>
 * Config JSON:
 * <pre>{@code
 * {
 *   "executor": "jsoup",
 *   "selectors": {
 *     "title": ".article-title",
 *     "content": ".article-body p",
 *     "links": "a[href]"
 *   },
 *   "maxResults": 10,
 *   "connectTimeout": 5000
 * }
 * }</pre>
 * <p>
 * <b>Requires Jsoup on classpath.</b> If Jsoup is not available, falls back to
 * a simple regex-based extraction with a warning.
 */
public class JsoupAgentExecutor implements TaskExecutor {

    private static final Logger log = LoggerFactory.getLogger(JsoupAgentExecutor.class);
    private static final int DEFAULT_CONNECT_TIMEOUT = 5000;
    private static final int DEFAULT_MAX_RESULTS = 50;
    private static final String USER_AGENT = "AgentClient/1.0 (Jsoup)";

    private final boolean jsoupAvailable;

    public JsoupAgentExecutor() {
        boolean avail;
        try {
            Class.forName("org.jsoup.Jsoup");
            avail = true;
        } catch (ClassNotFoundException e) {
            avail = false;
        }
        this.jsoupAvailable = avail;
        if (!avail) {
            log.warn("[jsoup] Jsoup library not found on classpath. "
                    + "Will use basic HTML extraction. Add jsoup to dependencies for full support.");
        }
    }

    @Override
    public String type() {
        return "jsoup";
    }

    @Override
    public String name() {
        return "HTML Parser Agent (Jsoup)";
    }

    @Override
    public TaskResult execute(TaskContext ctx) throws Exception {
        log.info("[{}] Starting HTML crawl: {}", type(), ctx.targetUrl());
        ctx.sendProgress("Fetching " + ctx.targetUrl());

        Map<String, Object> config = parseConfig(ctx.config());
        @SuppressWarnings("unchecked")
        Map<String, String> selectors = (Map<String, String>) config.getOrDefault("selectors", Collections.emptyMap());
        int maxResults = ((Number) config.getOrDefault("maxResults", DEFAULT_MAX_RESULTS)).intValue();
        int connectTimeout = ((Number) config.getOrDefault("connectTimeout", DEFAULT_CONNECT_TIMEOUT)).intValue();

        if (ctx.isCancelled()) return cancelled(ctx, "Cancelled before fetch");

        // Download HTML
        String html = downloadHtml(ctx.targetUrl(), connectTimeout, ctx);
        if (html == null) {
            return TaskResult.failure(ctx.taskId(), ctx.executionId(), null,
                    "Failed to download " + ctx.targetUrl(), ctx.startTime(), System.currentTimeMillis());
        }

        if (ctx.isCancelled()) return cancelled(ctx, "Cancelled after fetch");

        // Extract data
        Map<String, Object> extracted;
        if (jsoupAvailable) {
            extracted = extractWithJsoup(html, selectors, maxResults, ctx);
        } else {
            extracted = extractWithRegex(html, selectors, maxResults);
        }

        String resultJson = JsonUtil.toJson(extracted);
        log.info("[{}] Extracted {} fields from {}", type(), extracted.size(), ctx.targetUrl());
        ctx.sendProgress("Extracted " + extracted.size() + " fields, " + resultJson.length() + " chars");

        return TaskResult.success(ctx.taskId(), ctx.executionId(), null,
                resultJson, ctx.startTime(), System.currentTimeMillis());
    }

    // ─── HTML download ─────────────────────────────────────

    private String downloadHtml(String urlStr, int connectTimeout, TaskContext ctx) {
        try {
            URL url = new URL(urlStr);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(connectTimeout);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("User-Agent", USER_AGENT);
            conn.setRequestProperty("Accept", "text/html");
            conn.connect();

            if (ctx.isCancelled()) {
                conn.disconnect();
                return null;
            }

            int code = conn.getResponseCode();
            if (code < 200 || code >= 400) {
                log.warn("[{}] HTTP {} for {}", type(), code, urlStr);
                conn.disconnect();
                return null;
            }

            java.io.InputStream is = conn.getInputStream();
            String html = new java.util.Scanner(is, "UTF-8").useDelimiter("\\A").next();
            is.close();
            conn.disconnect();
            return html;
        } catch (IOException e) {
            log.error("[{}] Download error: {}", type(), e.getMessage());
            return null;
        }
    }

    // ─── Jsoup extraction ──────────────────────────────────

    @SuppressWarnings("unchecked")
    private Map<String, Object> extractWithJsoup(String html, Map<String, String> selectors,
                                                  int maxResults, TaskContext ctx) {
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            // Reflection to avoid compile-time dependency on Jsoup
            Class<?> jsoupClass = Class.forName("org.jsoup.Jsoup");
            Object doc = jsoupClass.getMethod("parse", String.class).invoke(null, html);

            for (Map.Entry<String, String> entry : selectors.entrySet()) {
                if (ctx.isCancelled()) break;
                String field = entry.getKey();
                String selector = entry.getValue();

                Object elements = doc.getClass().getMethod("select", String.class).invoke(doc, selector);
                List<?> elementList = (List<?>) elements;

                if (elementList.isEmpty()) {
                    result.put(field, Collections.emptyList());
                    continue;
                }

                int limit = Math.min(elementList.size(), maxResults);
                List<String> values = new ArrayList<>(limit);
                for (int i = 0; i < limit; i++) {
                    if (ctx.isCancelled()) break;
                    Object el = elementList.get(i);
                    String text = (String) el.getClass().getMethod("text").invoke(el);
                    if (text != null && !text.trim().isEmpty()) {
                        values.add(text.trim());
                    }
                }

                // If single-value field (e.g. "title"), unwrap list
                if (values.size() == 1 && field.matches("title|heading|author")) {
                    result.put(field, values.get(0));
                } else {
                    result.put(field, values);
                }
            }
        } catch (Exception e) {
            log.error("[{}] Jsoup extraction error: {}", type(), e.getMessage(), e);
            result.put("error", "Jsoup extraction failed: " + e.getMessage());
        }
        return result;
    }

    // ─── Regex fallback (no Jsoup) ─────────────────────────

    private Map<String, Object> extractWithRegex(String html, Map<String, String> selectors, int maxResults) {
        Map<String, Object> result = new LinkedHashMap<>();
        log.info("[{}] Using regex fallback extraction", type());

        for (Map.Entry<String, String> entry : selectors.entrySet()) {
            String field = entry.getKey();
            // Very basic: extract text between tags matching the selector hint
            // For tag selectors like "a" or "p", extract all inner text
            String tagHint = entry.getValue().replaceAll("[.#\\[\\] ].*", "");
            if (tagHint.isEmpty()) continue;

            java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
                    "<" + tagHint + "[^>]*>(.*?)</" + tagHint + ">",
                    java.util.regex.Pattern.DOTALL | java.util.regex.Pattern.CASE_INSENSITIVE);
            java.util.regex.Matcher matcher = pattern.matcher(html);

            List<String> values = new ArrayList<>();
            while (matcher.find() && values.size() < maxResults) {
                String text = matcher.group(1).replaceAll("<[^>]+>", "").trim();
                if (!text.isEmpty()) {
                    values.add(text);
                }
            }
            result.put(field, values.size() == 1 ? values.get(0) : values);
        }
        return result;
    }

    // ─── helpers ───────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseConfig(String configJson) {
        if (configJson == null || configJson.isEmpty()) return Collections.emptyMap();
        try {
            return JsonUtil.fromJson(configJson, Map.class);
        } catch (Exception e) {
            log.warn("[{}] Failed to parse config: {}", type(), e.getMessage());
            return Collections.emptyMap();
        }
    }

    private TaskResult cancelled(TaskContext ctx, String reason) {
        log.info("[{}] Task cancelled: {}", type(), ctx.taskId());
        return TaskResult.cancelled(ctx.taskId(), ctx.executionId(), null,
                reason, ctx.startTime(), System.currentTimeMillis());
    }
}
