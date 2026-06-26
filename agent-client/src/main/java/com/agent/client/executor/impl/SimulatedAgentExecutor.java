package com.agent.client.executor.impl;

import com.agent.client.executor.TaskContext;
import com.agent.client.executor.TaskExecutor;
import com.agent.client.executor.TaskResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Simulated agent — mimics work with random sleep + success/failure.
 * The default fallback executor (type = "simulated").
 */
public class SimulatedAgentExecutor implements TaskExecutor {

    private static final Logger log = LoggerFactory.getLogger(SimulatedAgentExecutor.class);

    private static final long MIN_SLEEP_MS = 5_000;
    private static final long MAX_SLEEP_MS = 15_000;
    private static final double SUCCESS_RATE = 0.8;

    @Override
    public String type() {
        return "simulated";
    }

    @Override
    public String name() {
        return "Simulated Agent (dev/test)";
    }

    @Override
    public TaskResult execute(TaskContext ctx) throws Exception {
        log.info("[{}] Simulating crawl for task: {}", type(), ctx.taskName());

        long totalMs = MIN_SLEEP_MS + (long) (Math.random() * (MAX_SLEEP_MS - MIN_SLEEP_MS));
        long sleepInterval = 1000; // check cancellation every second
        long elapsed = 0;

        while (elapsed < totalMs) {
            if (ctx.isCancelled()) {
                log.info("[{}] Task {} cancelled after {}ms", type(), ctx.taskId(), elapsed);
                return TaskResult.cancelled(ctx.taskId(), ctx.executionId(),
                        null, "Simulated task cancelled", ctx.startTime(), System.currentTimeMillis());
            }
            Thread.sleep(sleepInterval);
            elapsed += sleepInterval;
            ctx.sendProgress("Simulated " + (elapsed * 100 / totalMs) + "%");
        }

        boolean success = Math.random() < SUCCESS_RATE;
        if (success) {
            return TaskResult.success(ctx.taskId(), ctx.executionId(), null,
                    "Simulated crawl completed: " + ctx.targetUrl(),
                    ctx.startTime(), System.currentTimeMillis());
        } else {
            return TaskResult.failure(ctx.taskId(), ctx.executionId(), null,
                    "Simulated crawl failure (random)",
                    ctx.startTime(), System.currentTimeMillis());
        }
    }
}
