package com.agent.server.model;

/**
 * Predefined task template — users can select one and tweak fields.
 */
public class TaskTemplate {

    private String id;
    private String name;
    private String description;
    private String defaultName;
    private String targetUrl;
    private String config;
    private String cron;
    private int priority;

    public TaskTemplate() {}

    public TaskTemplate(String id, String name, String description,
                        String defaultName, String targetUrl, String config,
                        String cron, int priority) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.defaultName = defaultName;
        this.targetUrl = targetUrl;
        this.config = config;
        this.cron = cron;
        this.priority = priority;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getDefaultName() { return defaultName; }
    public void setDefaultName(String defaultName) { this.defaultName = defaultName; }

    public String getTargetUrl() { return targetUrl; }
    public void setTargetUrl(String targetUrl) { this.targetUrl = targetUrl; }

    public String getConfig() { return config; }
    public void setConfig(String config) { this.config = config; }

    public String getCron() { return cron; }
    public void setCron(String cron) { this.cron = cron; }

    public int getPriority() { return priority; }
    public void setPriority(int priority) { this.priority = priority; }
}
