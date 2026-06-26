package com.agent.server.es;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.core.GetResponse;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.agent.server.model.TaskExecution;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

/**
 * TaskExecution repository for Elasticsearch 8.x using the Java API Client.
 */
public class TaskExecutionRepository {

    private static final Logger log = LoggerFactory.getLogger(TaskExecutionRepository.class);
    private static final String INDEX = "agent_task_executions";

    private final ElasticsearchClient client;

    public TaskExecutionRepository(ElasticsearchClient client) {
        this.client = client;
    }

    public void save(TaskExecution execution) throws IOException {
        client.index(i -> i
                .index(INDEX)
                .id(execution.getExecutionId())
                .document(execution)
        );
        log.debug("Execution saved: {}", execution.getExecutionId());
    }

    public List<TaskExecution> findByTaskId(String taskId, int offset, int limit) throws IOException {
        SearchResponse<TaskExecution> response = client.search(s -> s
                        .index(INDEX)
                        .from(offset)
                        .size(limit)
                        .query(q -> q.term(t -> t.field("taskId").value(taskId)))
                        .sort(sort -> sort.field(f -> f.field("startTime").order(co.elastic.clients.elasticsearch._types.SortOrder.Desc))),
                TaskExecution.class
        );

        return response.hits().hits().stream()
                .map(Hit::source)
                .collect(Collectors.toList());
    }

    public TaskExecution findById(String executionId) throws IOException {
        GetResponse<TaskExecution> response = client.get(g -> g
                        .index(INDEX)
                        .id(executionId),
                TaskExecution.class
        );
        return response.found() ? response.source() : null;
    }
}
