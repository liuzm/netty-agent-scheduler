package com.agent.common.protocol.body;

/**
 * Body for client → server TASK_RESULT (0x06).
 */
public class TaskResultBody {

    private String taskId;
    private String executionId;
    private String clientId;
    private String status;      // SUCCESS / FAILED / CANCELLED / TIMEOUT
    private String result;      // result summary JSON
    private String errorMsg;
    private long startTime;
    private long endTime;

    public TaskResultBody() {}

    public TaskResultBody(String taskId, String executionId, String clientId,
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

    public String getTaskId()               { return taskId; }
    public void setTaskId(String id)        { this.taskId = id; }
    public String getExecutionId()          { return executionId; }
    public void setExecutionId(String id)   { this.executionId = id; }
    public String getClientId()             { return clientId; }
    public void setClientId(String id)      { this.clientId = id; }
    public String getStatus()               { return status; }
    public void setStatus(String s)         { this.status = s; }
    public String getResult()               { return result; }
    public void setResult(String r)         { this.result = r; }
    public String getErrorMsg()             { return errorMsg; }
    public void setErrorMsg(String e)       { this.errorMsg = e; }
    public long getStartTime()              { return startTime; }
    public void setStartTime(long t)        { this.startTime = t; }
    public long getEndTime()                { return endTime; }
    public void setEndTime(long t)          { this.endTime = t; }
}
