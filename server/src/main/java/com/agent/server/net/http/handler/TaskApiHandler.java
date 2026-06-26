package com.agent.server.net.http.handler;

import com.agent.common.util.JsonUtil;
import com.agent.server.manager.TaskManager;
import com.agent.server.manager.TemplateManager;
import com.agent.server.model.Task;
import com.agent.server.model.TaskExecution;
import com.agent.server.model.TaskTemplate;
import com.agent.server.net.http.ApiResponse;
import com.agent.server.net.http.HttpRouter;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpMethod;
import io.netty.handler.codec.http.QueryStringDecoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

public class TaskApiHandler {

    private static final Logger log = LoggerFactory.getLogger(TaskApiHandler.class);

    private final TaskManager taskManager;
    private final TemplateManager templateManager;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public TaskApiHandler(TaskManager taskManager, TemplateManager templateManager) {
        this.taskManager = taskManager;
        this.templateManager = templateManager;
    }

    public void registerRoutes(HttpRouter router) {
        router.register(HttpMethod.GET, "/api/tasks", this::listTasks);
        router.register(HttpMethod.POST, "/api/tasks", this::createTask);
        router.register(HttpMethod.POST, "/api/tasks/{taskId}/start", this::startTask);
        router.register(HttpMethod.POST, "/api/tasks/{taskId}/stop", this::stopTask);
        router.register(HttpMethod.GET, "/api/tasks/{taskId}/logs", this::getTaskLogs);
        router.register(HttpMethod.GET, "/api/task-templates", this::listTemplates);
        router.register(HttpMethod.GET, "/api/stats", this::getStats);
    }

    /**
     * GET /api/tasks?status=RUNNING&page=0&size=20
     */
    private String listTasks(FullHttpRequest request, Map<String, String> pathVars) {
        QueryStringDecoder decoder = new QueryStringDecoder(request.uri());
        Map<String, List<String>> params = decoder.parameters();

        String status = getParam(params, "status");
        int page = Integer.parseInt(getParam(params, "page", "0"));
        int size = Integer.parseInt(getParam(params, "size", "20"));

        List<Task> tasks = taskManager.listTasks(Math.max(0, page - 1) * size, size, status);
        long total = taskManager.countTasks(status);

        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("items", tasks);
        result.put("total", total);
        return JsonUtil.toJson(ApiResponse.success(result));
    }

    /**
     * POST /api/tasks
     * Body: { "name": "...", "config": "...", "targetUrl": "...", "cron": "...", "priority": 5 }
     */
    private String createTask(FullHttpRequest request, Map<String, String> pathVars) {
        try {
            byte[] bodyBytes = new byte[request.content().readableBytes()];
            request.content().readBytes(bodyBytes);
            Map<String, Object> body = MAPPER.readValue(bodyBytes, Map.class);

            String name = (String) body.get("name");
            String config = body.containsKey("config") ? MAPPER.writeValueAsString(body.get("config")) : "{}";
            String targetUrl = (String) body.get("targetUrl");
            String cron = (String) body.get("cron");
            int priority = body.containsKey("priority") ? ((Number) body.get("priority")).intValue() : 5;

            if (name == null || name.isEmpty()) {
                return JsonUtil.toJson(ApiResponse.error(400, "Task name is required"));
            }

            Task task = taskManager.createTask(name, config, targetUrl, cron, priority);
            log.info("Task created via API: {}", task.getTaskId());
            return JsonUtil.toJson(ApiResponse.success(task));
        } catch (Exception e) {
            log.error("Failed to create task", e);
            return JsonUtil.toJson(ApiResponse.error(400, "Invalid request body: " + e.getMessage()));
        }
    }

    /**
     * POST /api/tasks/{taskId}/start
     */
    private String startTask(FullHttpRequest request, Map<String, String> pathVars) {
        String taskId = pathVars.get("taskId");
        TaskManager.StartResult result = taskManager.startTask(taskId);
        if (result == null) {
            return JsonUtil.toJson(ApiResponse.error(400, "任务不存在: " + taskId));
        }
        if (!result.isSuccess()) {
            return JsonUtil.toJson(ApiResponse.error(400, result.getErrorMessage()));
        }
        return JsonUtil.toJson(ApiResponse.success(result.getExecution()));
    }

    /**
     * POST /api/tasks/{taskId}/stop
     */
    private String stopTask(FullHttpRequest request, Map<String, String> pathVars) {
        String taskId = pathVars.get("taskId");
        taskManager.stopTask(taskId);
        java.util.Map<String, Object> result = new java.util.HashMap<>();
        result.put("taskId", taskId);
        result.put("action", "stopped");
        return JsonUtil.toJson(ApiResponse.success(result));
    }

    /**
     * GET /api/tasks/{taskId}/logs?page=0&size=20
     */
    private String getTaskLogs(FullHttpRequest request, Map<String, String> pathVars) {
        String taskId = pathVars.get("taskId");
        QueryStringDecoder decoder = new QueryStringDecoder(request.uri());
        Map<String, List<String>> params = decoder.parameters();

        int page = Integer.parseInt(getParam(params, "page", "0"));
        int size = Integer.parseInt(getParam(params, "size", "20"));

        List<TaskExecution> executions = taskManager.getTaskExecutions(taskId, Math.max(0, page - 1) * size, size);
        return JsonUtil.toJson(ApiResponse.success(executions));
    }

    /**
     * GET /api/task-templates — predefined task templates.
     */
    private String listTemplates(FullHttpRequest request, Map<String, String> pathVars) {
        List<TaskTemplate> templates = templateManager.listTemplates();
        return JsonUtil.toJson(ApiResponse.success(templates));
    }

    /**
     * GET /api/stats - Dashboard statistics.
     */
    private String getStats(FullHttpRequest request, Map<String, String> pathVars) {
        Map<String, Object> stats = taskManager.getStats();
        return JsonUtil.toJson(ApiResponse.success(stats));
    }

    private String getParam(Map<String, List<String>> params, String key) {
        List<String> values = params.get(key);
        return (values != null && !values.isEmpty()) ? values.get(0) : null;
    }

    private String getParam(Map<String, List<String>> params, String key, String defaultValue) {
        String value = getParam(params, key);
        return value != null ? value : defaultValue;
    }
}
