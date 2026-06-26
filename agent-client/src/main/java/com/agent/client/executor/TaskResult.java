package com.agent.client.executor;

/**
 * Result of a task execution, returned by TaskExecutor implementations.
 */
public class TaskResult {

    private final String taskId;
    private final String executionId;
    private final String clientId;
    private final String status;   // SUCCESS, FAILED, CANCELLED
    private final String result;   // result data / summary
    private final String errorMsg;
    private final long startTime;
    private final long endTime;

    public static TaskResult success(String taskId, String executionId, String clientId,
                                      String result, long startTime, long endTime) {
        return new TaskResult(taskId, executionId, clientId, "SUCCESS", result, null, startTime, endTime);
    }

    public static TaskResult failure(String taskId, String executionId, String clientId,
                                      String errorMsg, long startTime, long endTime) {
        return new TaskResult(taskId, executionId, clientId, "FAILED", null, errorMsg, startTime, endTime);
    }

    public static TaskResult cancelled(String taskId, String executionId, String clientId,
                                        String errorMsg, long startTime, long endTime) {
        return new TaskResult(taskId, executionId, clientId, "CANCELLED", null, errorMsg, startTime, endTime);
    }

    private TaskResult(String taskId, String executionId, String clientId,
                       String status, String result, String errorMsg,
                       long startTime, long endTime) {
        this.taskId = taskId;
        this.executionId = executionId;
        this.clientId = clientId;
        this.status = status;
        this.result = result;
        this.errorMsg = errorMsg;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public String getTaskId() { return taskId; }
    public String getExecutionId() { return executionId; }
    public String getClientId() { return clientId; }
    public String getStatus() { return status; }
    public String getResult() { return result; }
    public String getErrorMsg() { return errorMsg; }
    public long getStartTime() { return startTime; }
    public long getEndTime() { return endTime; }

    @Override
    public String toString() {
        return "TaskResult{taskId=" + taskId + ", executionId=" + executionId
                + ", status=" + status + ", result=" + result + ", error=" + errorMsg + "}";
    }
}
