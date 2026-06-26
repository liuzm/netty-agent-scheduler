package com.agent.common.protocol.body;

/**
 * Body for server → client TASK_STOP (0x07).
 */
public class TaskStopBody {

    private String taskId;
    private String executionId;
    private String reason;

    public TaskStopBody() {}

    public TaskStopBody(String taskId, String executionId, String reason) {
        this.taskId = taskId;
        this.executionId = executionId;
        this.reason = reason;
    }

    public String getTaskId()               { return taskId; }
    public void setTaskId(String id)        { this.taskId = id; }
    public String getExecutionId()          { return executionId; }
    public void setExecutionId(String id)   { this.executionId = id; }
    public String getReason()               { return reason; }
    public void setReason(String r)         { this.reason = r; }
}
