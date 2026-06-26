package com.agent.client.executor;

/**
 * Pluggable task executor — the extension point for agent logic.
 * <p>
 * Implementations must be thread-safe and respect {@link TaskContext#isCancelled()}.
 * Register via:
 * <ul>
 *   <li>{@link TaskExecutorRegistry#register(TaskExecutor)} — programmatic</li>
 *   <li>{@code META-INF/services/com.agent.client.executor.TaskExecutor} — Java SPI</li>
 * </ul>
 * <p>
 * The {@link #type()} value corresponds to the {@code "executor"} field in the
 * task config JSON sent by the server.
 */
public interface TaskExecutor {

    /**
     * Unique type identifier, e.g. {@code "simulated"}, {@code "http"}, {@code "shell"}.
     * This is how the framework selects which executor to use for a given task.
     */
    String type();

    /**
     * Human-readable display name, e.g. "HTTP Agent".
     */
    String name();

    /**
     * Execute the task. Called from the client's task worker thread pool.
     * <ul>
     *   <li>Long-running work goes here — networking, parsing, file I/O, etc.</li>
     *   <li>Periodically check {@link TaskContext#isCancelled()} and return
     *       {@link TaskResult#cancelled(...)} if true.</li>
     *   <li>Any thrown exception is caught by the framework and reported as FAILED.</li>
     *   <li>{@link InterruptedException} is treated as CANCELLED.</li>
     * </ul>
     *
     * @param context execution metadata + lifecycle hooks
     * @return the execution result (never null)
     */
    TaskResult execute(TaskContext context) throws Exception;
}
