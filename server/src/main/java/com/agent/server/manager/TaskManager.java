package com.agent.server.manager;

import com.agent.common.protocol.Message;
import com.agent.common.protocol.MessageType;
import com.agent.common.protocol.body.TaskDispatchBody;
import com.agent.common.protocol.body.TaskResultBody;
import com.agent.common.protocol.body.TaskStopBody;
import com.agent.common.util.JsonUtil;
import com.agent.common.util.SequenceGenerator;
import com.agent.server.es.TaskExecutionRepository;
import com.agent.server.es.TaskRepository;
import com.agent.server.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class TaskManager {

    private static final Logger log = LoggerFactory.getLogger(TaskManager.class);

    private final ConcurrentHashMap<String, Task> tasksById = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, TaskExecution> executionsById = new ConcurrentHashMap<>();

    private final ClientManager clientManager;
    private final TaskRepository taskRepository;
    private final TaskExecutionRepository taskExecutionRepository;
    private final SequenceGenerator sequenceGenerator = new SequenceGenerator();

    public TaskManager(ClientManager clientManager, TaskRepository taskRepository,
                       TaskExecutionRepository taskExecutionRepository) {
        this.clientManager = clientManager;
        this.taskRepository = taskRepository;
        this.taskExecutionRepository = taskExecutionRepository;
    }

    /**
     * Create a new task and save it to Elasticsearch.
     */
    public Task createTask(String name, String config, String targetUrl, String cron, int priority) {
        String taskId = UUID.randomUUID().toString();
        long now = System.currentTimeMillis();

        Task task = new Task(taskId, name, config, targetUrl, cron, priority,
                TaskStatus.PENDING, now, now, null);

        tasksById.put(taskId, task);

        try {
            taskRepository.save(task);
        } catch (Exception e) {
            log.error("Failed to save task to ES: {}", taskId, e);
        }

        log.info("Task created: {}", task);
        return task;
    }

    /**
     * Start a task by finding an idle client and dispatching it.
     */
    public StartResult startTask(String taskId) {
        Task task = getTask(taskId);
        if (task == null) {
            log.warn("Task not found: {}", taskId);
            return StartResult.fail("任务不存在: " + taskId);
        }

        if (task.getStatus() != TaskStatus.PENDING) {
            log.warn("Task {} is not in PENDING status, current: {}", taskId, task.getStatus());
            return StartResult.fail("任务状态不是「待执行」，当前状态: " + task.getStatus());
        }

        int onlineCount = clientManager.getOnlineCount();
        if (onlineCount == 0) {
            log.warn("No client connected (0 online) for task {}", taskId);
            return StartResult.fail("无可用的客户端：当前没有Agent客户端连接到服务器，请先启动 agent-client");
        }

        ClientInfo idleClient = clientManager.getIdleClient();
        if (idleClient == null) {
            log.warn("No idle client ({} online, all busy) for task {}", onlineCount, taskId);
            return StartResult.fail("无可用的空闲客户端：" + onlineCount + " 个在线客户端均正在执行任务，请等待或新增客户端");
        }

        TaskExecution execution = dispatchTask(task, idleClient.getClientId());
        return StartResult.success(execution);
    }

    /**
     * Start a task on a specific client.
     */
    public StartResult startTaskOnClient(String taskId, String clientId) {
        Task task = getTask(taskId);
        if (task == null) {
            return StartResult.fail("任务不存在: " + taskId);
        }

        if (task.getStatus() != TaskStatus.PENDING) {
            return StartResult.fail("任务状态不是「待执行」，当前状态: " + task.getStatus());
        }

        if (clientManager.getClient(clientId) == null) {
            return StartResult.fail("指定客户端不存在或已离线: " + clientId);
        }

        TaskExecution execution = dispatchTask(task, clientId);
        return StartResult.success(execution);
    }

    private TaskExecution dispatchTask(Task task, String clientId) {
        String executionId = UUID.randomUUID().toString();
        long now = System.currentTimeMillis();

        TaskExecution execution = new TaskExecution(
                executionId, task.getTaskId(), clientId,
                now, 0, TaskStatus.RUNNING, null, null
        );

        // Update task state
        task.setStatus(TaskStatus.RUNNING);
        task.setAssignedClientId(clientId);
        task.setUpdateTime(now);

        // Assign to client
        clientManager.assignTask(clientId, task.getTaskId());

        // Track execution
        executionsById.put(executionId, execution);

        // Save to ES
        try {
            taskRepository.update(task);
            taskExecutionRepository.save(execution);
        } catch (Exception e) {
            log.error("Failed to save to ES during task dispatch", e);
        }

        // Send TASK_DISPATCH message
        TaskDispatchBody dispatchBody = new TaskDispatchBody(
                task.getTaskId(), executionId, task.getName(),
                task.getConfig(), task.getTargetUrl(),
                task.getCron(), task.getPriority()
        );
        byte[] bodyBytes = JsonUtil.toJsonBytes(dispatchBody);
        Message dispatchMsg = new Message(MessageType.TASK_DISPATCH, sequenceGenerator.next(), bodyBytes);
        clientManager.sendToClient(clientId, dispatchMsg);

        log.info("Task {} dispatched to client {} (execution={})", task.getTaskId(), clientId, executionId);
        return execution;
    }

    /**
     * Stop a running task.
     */
    public void stopTask(String taskId) {
        Task task = getTask(taskId);
        if (task == null) {
            log.warn("Task not found: {}", taskId);
            return;
        }

        if (task.getStatus() != TaskStatus.RUNNING) {
            log.warn("Task {} is not RUNNING, current: {}", taskId, task.getStatus());
            return;
        }

        String clientId = task.getAssignedClientId();
        if (clientId != null) {
            // Send TASK_STOP to the assigned client
            TaskStopBody stopBody = new TaskStopBody(taskId, null, "Manually stopped");
            byte[] bodyBytes = JsonUtil.toJsonBytes(stopBody);
            Message stopMsg = new Message(MessageType.TASK_STOP, sequenceGenerator.next(), bodyBytes);
            clientManager.sendToClient(clientId, stopMsg);
        }

        task.setStatus(TaskStatus.CANCELLED);
        task.setUpdateTime(System.currentTimeMillis());

        try {
            taskRepository.update(task);
        } catch (Exception e) {
            log.error("Failed to update task status in ES: {}", taskId, e);
        }

        log.info("Task stopped: {}", taskId);
    }

    /**
     * Handle a task result reported by a client.
     */
    public void handleTaskResult(TaskResultBody resultBody) {
        String executionId = resultBody.getExecutionId();
        String taskId = resultBody.getTaskId();
        String clientId = resultBody.getClientId();

        TaskExecution execution = executionsById.get(executionId);
        if (execution == null) {
            log.warn("Execution not found: {}", executionId);
            return;
        }

        // Update execution
        TaskStatus execStatus;
        try {
            execStatus = TaskStatus.valueOf(resultBody.getStatus());
        } catch (IllegalArgumentException e) {
            execStatus = TaskStatus.FAILED;
        }
        execution.setStatus(execStatus);
        execution.setResult(resultBody.getResult());
        execution.setErrorMsg(resultBody.getErrorMsg());
        execution.setEndTime(resultBody.getEndTime());

        // Update task
        Task task = getTask(taskId);
        if (task != null) {
            task.setStatus(execStatus);
            task.setUpdateTime(System.currentTimeMillis());
            task.setAssignedClientId(null);

            try {
                taskRepository.update(task);
            } catch (Exception e) {
                log.error("Failed to update task in ES: {}", taskId, e);
            }
        }

        // Save execution update
        try {
            taskExecutionRepository.save(execution);
        } catch (Exception e) {
            log.error("Failed to save execution to ES: {}", executionId, e);
        }

        // Release the client
        clientManager.releaseTask(clientId);

        log.info("Task result received: task={}, execution={}, status={}", taskId, executionId, execStatus);
    }

    public Task getTask(String taskId) {
        // Try memory first, then ES
        Task task = tasksById.get(taskId);
        if (task == null) {
            try {
                task = taskRepository.findById(taskId);
                if (task != null) {
                    tasksById.put(taskId, task);
                }
            } catch (Exception e) {
                log.error("Failed to get task from ES: {}", taskId, e);
            }
        }
        return task;
    }

    public List<Task> listTasks(int offset, int limit, String statusFilter) {
        try {
            return taskRepository.search(statusFilter, offset, limit);
        } catch (Exception e) {
            log.error("Failed to list tasks from ES", e);
            // Fallback to in-memory
            return tasksById.values().stream()
                    .filter(t -> statusFilter == null || statusFilter.isEmpty() || t.getStatus().name().equals(statusFilter))
                    .sorted(Comparator.comparingLong(Task::getCreateTime).reversed())
                    .skip(offset)
                    .limit(limit)
                    .collect(Collectors.toList());
        }
    }

    public long countTasks(String statusFilter) {
        try {
            return taskRepository.count(statusFilter);
        } catch (Exception e) {
            log.error("Failed to count tasks from ES", e);
            // Fallback to in-memory
            return tasksById.values().stream()
                    .filter(t -> statusFilter == null || statusFilter.isEmpty() || t.getStatus().name().equals(statusFilter))
                    .count();
        }
    }

    public List<TaskExecution> getTaskExecutions(String taskId, int offset, int limit) {
        try {
            return taskExecutionRepository.findByTaskId(taskId, offset, limit);
        } catch (Exception e) {
            log.error("Failed to get task executions from ES", e);
            return Collections.emptyList();
        }
    }

    public TaskExecution getTaskExecution(String executionId) {
        TaskExecution execution = executionsById.get(executionId);
        if (execution == null) {
            try {
                execution = taskExecutionRepository.findById(executionId);
                if (execution != null) {
                    executionsById.put(executionId, execution);
                }
            } catch (Exception e) {
                log.error("Failed to get execution from ES: {}", executionId, e);
            }
        }
        return execution;
    }

    /**
     * Return dashboard statistics.
     */
    public Map<String, Object> getStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("onlineCount", clientManager.getOnlineCount());
        stats.put("busyCount", clientManager.getBusyCount());

        int totalTasks = 0;
        int pendingTasks = 0;
        int runningTasks = 0;
        int successCount = 0;
        int failedCount = 0;

        for (Task task : tasksById.values()) {
            totalTasks++;
            switch (task.getStatus()) {
                case PENDING:   pendingTasks++; break;
                case RUNNING:   runningTasks++; break;
                case SUCCESS:   successCount++; break;
                case FAILED:
                case TIMEOUT:
                case CANCELLED: failedCount++; break;
            }
        }

        stats.put("totalTasks", totalTasks);
        stats.put("pendingTasks", pendingTasks);
        stats.put("runningTasks", runningTasks);
        stats.put("successCount", successCount);
        stats.put("failedCount", failedCount);

        return stats;
    }

    // ─── Start result ──────────────────────────────────────

    public static class StartResult {
        private final boolean success;
        private final String errorMessage;
        private final TaskExecution execution;

        private StartResult(boolean success, String errorMessage, TaskExecution execution) {
            this.success = success;
            this.errorMessage = errorMessage;
            this.execution = execution;
        }

        public static StartResult success(TaskExecution execution) {
            return new StartResult(true, null, execution);
        }

        public static StartResult fail(String errorMessage) {
            return new StartResult(false, errorMessage, null);
        }

        public boolean isSuccess() { return success; }
        public String getErrorMessage() { return errorMessage; }
        public TaskExecution getExecution() { return execution; }
    }
}
