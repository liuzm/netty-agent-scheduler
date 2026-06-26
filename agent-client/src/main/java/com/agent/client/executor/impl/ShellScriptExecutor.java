package com.agent.client.executor.impl;

import com.agent.client.executor.TaskContext;
import com.agent.client.executor.TaskExecutor;
import com.agent.client.executor.TaskResult;
import com.agent.common.util.JsonUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.io.LineNumberReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Executes external shell scripts or commands.
 * <p>
 * Config JSON:
 * <pre>{@code
 * {
 *   "executor": "shell",
 *   "command": "python3 /scripts/agent.py --url {targetUrl}",
 *   "workDir": "/opt/agent",
 *   "timeoutSeconds": 60,
 *   "env": {"API_KEY": "xxx"}
 * }
 * }</pre>
 * The placeholder {@code {targetUrl}} is replaced with the task's target URL.
 */
public class ShellScriptExecutor implements TaskExecutor {

    private static final Logger log = LoggerFactory.getLogger(ShellScriptExecutor.class);
    private static final long DEFAULT_TIMEOUT_SECONDS = 60;

    @Override
    public String type() {
        return "shell";
    }

    @Override
    public String name() {
        return "Shell Script Executor";
    }

    @Override
    public TaskResult execute(TaskContext ctx) throws Exception {
        String rawCommand = extractCommand(ctx.config());
        if (rawCommand == null || rawCommand.trim().isEmpty()) {
            return TaskResult.failure(ctx.taskId(), ctx.executionId(), null,
                    "No 'command' specified in task config", ctx.startTime(), System.currentTimeMillis());
        }

        String command = rawCommand.replace("{targetUrl}", ctx.targetUrl() != null ? ctx.targetUrl() : "");
        long timeoutSec = extractTimeout(ctx.config());

        log.info("[{}] Executing: {}", type(), command);
        ctx.sendProgress("Executing: " + command);

        ProcessBuilder pb = new ProcessBuilder(parseCommand(command));
        pb.redirectErrorStream(true);

        String workDir = extractWorkDir(ctx.config());
        if (workDir != null && !workDir.isEmpty()) {
            pb.directory(new java.io.File(workDir));
        }

        // Optional environment variables
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> configMap = JsonUtil.fromJson(ctx.config(), Map.class);
            if (configMap.containsKey("env")) {
                @SuppressWarnings("unchecked")
                Map<String, String> env = (Map<String, String>) configMap.get("env");
                pb.environment().putAll(env);
            }
        } catch (Exception ignored) {
            // config parsing is best-effort
        }

        Process process = pb.start();
        List<String> outputLines = new ArrayList<>();
        StringBuilder fullOutput = new StringBuilder();

        try (LineNumberReader reader = new LineNumberReader(new InputStreamReader(process.getInputStream()))) {
            long deadline = System.currentTimeMillis() + timeoutSec * 1000;
            String line;
            while ((line = reader.readLine()) != null) {
                if (ctx.isCancelled()) {
                    process.destroyForcibly();
                    log.warn("[{}] Process killed (cancelled)", type());
                    return TaskResult.cancelled(ctx.taskId(), ctx.executionId(), null,
                            "Shell task cancelled by server", ctx.startTime(), System.currentTimeMillis());
                }
                if (System.currentTimeMillis() > deadline) {
                    process.destroyForcibly();
                    log.warn("[{}] Process timed out after {}s", type(), timeoutSec);
                    return TaskResult.failure(ctx.taskId(), ctx.executionId(), null,
                            "Command timed out after " + timeoutSec + "s",
                            ctx.startTime(), System.currentTimeMillis());
                }
                outputLines.add(line);
                fullOutput.append(line).append("\n");
                ctx.sendProgress("[line " + reader.getLineNumber() + "] " + line);
            }
        }

        boolean finished = process.waitFor(5, TimeUnit.SECONDS);
        if (!finished) {
            process.destroyForcibly();
        }

        int exitCode = finished ? process.exitValue() : -1;
        String summary = "exitCode=" + exitCode + ", lines=" + outputLines.size();

        if (exitCode == 0) {
            log.info("[{}] Command succeeded: exit={}, lines={}", type(), exitCode, outputLines.size());
            return TaskResult.success(ctx.taskId(), ctx.executionId(), null,
                    summary + "\n" + fullOutput, ctx.startTime(), System.currentTimeMillis());
        } else {
            log.warn("[{}] Command failed: exit={}", type(), exitCode);
            return TaskResult.failure(ctx.taskId(), ctx.executionId(), null,
                    summary + "\n" + fullOutput, ctx.startTime(), System.currentTimeMillis());
        }
    }

    // ─── config parsing helpers ────────────────────────────

    private String extractCommand(String configJson) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = JsonUtil.fromJson(configJson, Map.class);
            return (String) map.getOrDefault("command", "echo 'no command configured'");
        } catch (Exception e) {
            return "echo 'no command configured'";
        }
    }

    private long extractTimeout(String configJson) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = JsonUtil.fromJson(configJson, Map.class);
            if (map.containsKey("timeoutSeconds")) {
                return ((Number) map.get("timeoutSeconds")).longValue();
            }
        } catch (Exception ignored) {}
        return DEFAULT_TIMEOUT_SECONDS;
    }

    private String extractWorkDir(String configJson) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = JsonUtil.fromJson(configJson, Map.class);
            return (String) map.get("workDir");
        } catch (Exception ignored) { return null; }
    }

    private List<String> parseCommand(String command) {
        // Simple shell-like split: feed the whole command to /bin/sh -c
        List<String> cmd = new ArrayList<>();
        cmd.add("/bin/sh");
        cmd.add("-c");
        cmd.add(command);
        return cmd;
    }
}
