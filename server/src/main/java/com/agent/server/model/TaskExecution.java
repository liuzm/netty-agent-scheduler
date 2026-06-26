package com.agent.server.model;

public class TaskExecution {

    private String executionId;
    private String taskId;
    private String clientId;
    private long startTime;
    private long endTime;
    private TaskStatus status;
    private String result;
    private String errorMsg;

    public TaskExecution() {}

    public TaskExecution(String executionId, String taskId, String clientId,
                         long startTime, long endTime, TaskStatus status,
                         String result, String errorMsg) {
        this.executionId = executionId;
        this.taskId = taskId;
        this.clientId = clientId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;
        this.result = result;
        this.errorMsg = errorMsg;
    }

    public String getExecutionId() { return executionId; }
    public void setExecutionId(String executionId) { this.executionId = executionId; }

    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }

    public String getClientId() { return clientId; }
    public void setClientId(String clientId) { this.clientId = clientId; }

    public long getStartTime() { return startTime; }
    public void setStartTime(long startTime) { this.startTime = startTime; }

    public long getEndTime() { return endTime; }
    public void setEndTime(long endTime) { this.endTime = endTime; }

    public TaskStatus getStatus() { return status; }
    public void setStatus(TaskStatus status) { this.status = status; }

    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }

    public String getErrorMsg() { return errorMsg; }
    public void setErrorMsg(String errorMsg) { this.errorMsg = errorMsg; }

    @Override
    public String toString() {
        return "TaskExecution{executionId='" + executionId + "', taskId='" + taskId
                + "', clientId='" + clientId + "', status=" + status
                + "', startTime=" + startTime + ", endTime=" + endTime + "}";
    }
}
