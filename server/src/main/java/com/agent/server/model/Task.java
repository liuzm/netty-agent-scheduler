package com.agent.server.model;

public class Task {

    private String taskId;
    private String name;
    private String config;
    private String targetUrl;
    private String cron;
    private int priority;
    private TaskStatus status;
    private long createTime;
    private long updateTime;
    private String assignedClientId;

    public Task() {}

    public Task(String taskId, String name, String config, String targetUrl,
                String cron, int priority, TaskStatus status,
                long createTime, long updateTime, String assignedClientId) {
        this.taskId = taskId;
        this.name = name;
        this.config = config;
        this.targetUrl = targetUrl;
        this.cron = cron;
        this.priority = priority;
        this.status = status;
        this.createTime = createTime;
        this.updateTime = updateTime;
        this.assignedClientId = assignedClientId;
    }

    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getConfig() { return config; }
    public void setConfig(String config) { this.config = config; }

    public String getTargetUrl() { return targetUrl; }
    public void setTargetUrl(String targetUrl) { this.targetUrl = targetUrl; }

    public String getCron() { return cron; }
    public void setCron(String cron) { this.cron = cron; }

    public int getPriority() { return priority; }
    public void setPriority(int priority) { this.priority = priority; }

    public TaskStatus getStatus() { return status; }
    public void setStatus(TaskStatus status) { this.status = status; }

    public long getCreateTime() { return createTime; }
    public void setCreateTime(long createTime) { this.createTime = createTime; }

    public long getUpdateTime() { return updateTime; }
    public void setUpdateTime(long updateTime) { this.updateTime = updateTime; }

    public String getAssignedClientId() { return assignedClientId; }
    public void setAssignedClientId(String assignedClientId) { this.assignedClientId = assignedClientId; }

    @Override
    public String toString() {
        return "Task{taskId='" + taskId + "', name='" + name + "', targetUrl='" + targetUrl
                + "', priority=" + priority + ", status=" + status
                + ", assignedClientId='" + assignedClientId + "'}";
    }
}
