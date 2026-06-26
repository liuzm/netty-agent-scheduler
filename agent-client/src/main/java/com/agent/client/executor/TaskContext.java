package com.agent.client.executor;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Execution context passed to TaskExecutor#execute().
 * Provides task metadata, cancellation check, and optional progress callback.
 * <p>
 * Thread-safety: this object is mutated by the stop-signal thread (calling
 * {@link #cancel()}) and read by the executor thread. All fields use
 * volatile or concurrent data structures.
 */
public class TaskContext {

    private final String taskId;
    private final String executionId;
    private final String taskName;
    private final String config;       // raw JSON config string from server
    private final String targetUrl;
    private final String cron;
    private final int priority;
    private final String executorType; // which executor type to use

    private final long startTime;
    private volatile boolean cancelled;
    private volatile Consumer<String> progressCallback;
    private final Map<String, Object> attributes = new ConcurrentHashMap<>();

    public TaskContext(String taskId, String executionId, String taskName,
                       String config, String targetUrl, String cron,
                       int priority, String executorType) {
        this(taskId, executionId, taskName, config, targetUrl, cron,
             priority, executorType, System.currentTimeMillis());
    }

    public TaskContext(String taskId, String executionId, String taskName,
                       String config, String targetUrl, String cron,
                       int priority, String executorType, long startTime) {
        this.taskId = taskId;
        this.executionId = executionId;
        this.taskName = taskName;
        this.config = config;
        this.targetUrl = targetUrl;
        this.cron = cron;
        this.priority = priority;
        this.executorType = executorType;
        this.startTime = startTime;
    }

    // ─── task metadata ────────────────────────────────────

    public String taskId()          { return taskId; }
    public String executionId()     { return executionId; }
    public String taskName()        { return taskName; }
    public String config()          { return config; }
    public String targetUrl()       { return targetUrl; }
    public String cron()            { return cron; }
    public int priority()           { return priority; }
    public String executorType()    { return executorType; }
    public long startTime()         { return startTime; }

    // ─── lifecycle ─────────────────────────────────────────

    public boolean isCancelled()    { return cancelled; }

    /** Called by the stop-signal handler to mark this execution cancelled. */
    public void cancel()            { this.cancelled = true; }

    // ─── progress reporting (optional) ────────────────────

    /**
     * Set a callback for progress updates (e.g. "Scraping page 3/10").
     * Called by the client framework; executors just call {@link #sendProgress(String)}.
     */
    public void onProgress(Consumer<String> callback) {
        this.progressCallback = callback;
    }

    /**
     * Executors call this to report progress. Safe to call from any thread.
     */
    public void sendProgress(String message) {
        Consumer<String> cb = progressCallback;
        if (cb != null) {
            cb.accept(message);
        }
    }

    // ─── attributes (extensible key-value bag) ────────────

    /**
     * Put an arbitrary attribute for inter-component communication.
     */
    public void setAttribute(String key, Object value) {
        attributes.put(key, value);
    }

    @SuppressWarnings("unchecked")
    public <T> T getAttribute(String key) {
        return (T) attributes.get(key);
    }

    @Override
    public String toString() {
        return "TaskContext{taskId=" + taskId + ", executionId=" + executionId
                + ", name=" + taskName + ", targetUrl=" + targetUrl
                + ", executorType=" + executorType + ", cancelled=" + cancelled + "}";
    }
}
