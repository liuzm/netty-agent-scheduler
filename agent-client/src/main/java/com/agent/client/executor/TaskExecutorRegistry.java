package com.agent.client.executor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central registry of {@link TaskExecutor} implementations.
 * <p>
 * Executors are resolved by {@code type()} — the {@code "executor"} field in the
 * task config JSON determines which executor runs the task. Falls back to
 * {@link #DEFAULT_TYPE} when no match is found.
 * <p>
 * Supports:
 * <ul>
 *   <li>Programmatic registration via {@link #register(TaskExecutor)}</li>
 *   <li>Java SPI auto-discovery via {@code META-INF/services/com.agent.client.executor.TaskExecutor}</li>
 * </ul>
 */
public class TaskExecutorRegistry {

    private static final Logger log = LoggerFactory.getLogger(TaskExecutorRegistry.class);

    /** Default executor type when the task doesn't specify one. */
    public static final String DEFAULT_TYPE = "simulated";

    private final Map<String, TaskExecutor> executors = new ConcurrentHashMap<>();

    /**
     * Create a registry and auto-load executors via Java SPI.
     */
    public TaskExecutorRegistry() {
        loadFromSpi();
    }

    /**
     * Register an executor. Overwrites if the same type already exists.
     */
    public void register(TaskExecutor executor) {
        executors.put(executor.type(), executor);
        log.info("Registered TaskExecutor: type={}, name={}", executor.type(), executor.name());
    }

    /**
     * Remove an executor by type.
     */
    public void unregister(String type) {
        executors.remove(type);
    }

    /**
     * Look up an executor by type. Falls back to {@link #DEFAULT_TYPE} if not found.
     */
    public TaskExecutor get(String type) {
        TaskExecutor ex = executors.get(type);
        if (ex != null) {
            return ex;
        }
        log.warn("No executor registered for type '{}', falling back to '{}'", type, DEFAULT_TYPE);
        return executors.get(DEFAULT_TYPE);
    }

    /**
     * All registered executor types.
     */
    public Set<String> types() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(executors.keySet()));
    }

    /**
     * All registered executors.
     */
    public Collection<TaskExecutor> all() {
        return Collections.unmodifiableCollection(executors.values());
    }

    // ─── SPI loading ───────────────────────────────────────

    private void loadFromSpi() {
        try {
            ServiceLoader<TaskExecutor> loader = ServiceLoader.load(TaskExecutor.class);
            for (TaskExecutor executor : loader) {
                register(executor);
            }
        } catch (Exception e) {
            log.warn("Failed to load TaskExecutor via SPI: {}", e.getMessage());
        }
    }
}
