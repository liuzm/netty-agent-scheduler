package com.agent.common.protocol.body;

/**
 * Body for server → client TASK_DISPATCH (0x05).
 */
public class TaskDispatchBody {

    private String taskId;
    private String executionId;
    private String name;
    private String config;       // JSON config for the agent
    private String targetUrl;
    private String cron;         // cron expression, null = execute immediately
    private int priority;        // 0=low, 5=normal, 10=high

    public TaskDispatchBody() {}

    public TaskDispatchBody(String taskId, String executionId, String name,
                            String config, String targetUrl, String cron, int priority) {
        this.taskId = taskId;
        this.executionId = executionId;
        this.name = name;
        this.config = config;
        this.targetUrl = targetUrl;
        this.cron = cron;
        this.priority = priority;
    }

    public String getTaskId()               { return taskId; }
    public void setTaskId(String id)        { this.taskId = id; }
    public String getExecutionId()          { return executionId; }
    public void setExecutionId(String id)   { this.executionId = id; }
    public String getName()                 { return name; }
    public void setName(String n)           { this.name = n; }
    public String getConfig()               { return config; }
    public void setConfig(String c)         { this.config = c; }
    public String getTargetUrl()            { return targetUrl; }
    public void setTargetUrl(String u)      { this.targetUrl = u; }
    public String getCron()                 { return cron; }
    public void setCron(String c)           { this.cron = c; }
    public int getPriority()                { return priority; }
    public void setPriority(int p)          { this.priority = p; }
}
