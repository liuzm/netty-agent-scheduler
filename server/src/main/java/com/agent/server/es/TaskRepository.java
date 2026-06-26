package com.agent.server.es;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.core.GetResponse;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.agent.server.model.Task;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Task repository for Elasticsearch 8.x using the Java API Client.
 */
public class TaskRepository {

    private static final Logger log = LoggerFactory.getLogger(TaskRepository.class);
    private static final String INDEX = "agent_tasks";

    private final ElasticsearchClient client;

    public TaskRepository(ElasticsearchClient client) {
        this.client = client;
    }

    public void save(Task task) throws IOException {
        client.index(i -> i
                .index(INDEX)
                .id(task.getTaskId())
                .document(task)
        );
        log.debug("Task saved: {}", task.getTaskId());
    }

    public Task findById(String taskId) throws IOException {
        GetResponse<Task> response = client.get(g -> g
                        .index(INDEX)
                        .id(taskId),
                Task.class
        );
        return response.found() ? response.source() : null;
    }

    public void update(Task task) throws IOException {
        client.update(u -> u
                        .index(INDEX)
                        .id(task.getTaskId())
                        .doc(task)
                        .docAsUpsert(true),
                Task.class
        );
        log.debug("Task updated: {}", task.getTaskId());
    }

    public List<Task> search(String statusFilter, int offset, int limit) throws IOException {
        SearchResponse<Task> response = client.search(s -> {
                    s.index(INDEX)
                     .from(offset)
                     .size(limit)
                     .trackTotalHits(th -> th.enabled(true));

                    if (statusFilter != null && !statusFilter.isEmpty()) {
                        s.query(q -> q.term(t -> t.field("status").value(statusFilter)));
                    } else {
                        s.query(q -> q.matchAll(m -> m));
                    }
                    return s;
                },
                Task.class
        );

        return response.hits().hits().stream()
                .map(Hit::source)
                .collect(Collectors.toList());
    }

    public long count(String statusFilter) throws IOException {
        SearchResponse<Task> response = client.search(s -> {
                    s.index(INDEX)
                     .size(0)
                     .trackTotalHits(th -> th.enabled(true));

                    if (statusFilter != null && !statusFilter.isEmpty()) {
                        s.query(q -> q.term(t -> t.field("status").value(statusFilter)));
                    } else {
                        s.query(q -> q.matchAll(m -> m));
                    }
                    return s;
                },
                Task.class
        );

        return response.hits().total() != null ? response.hits().total().value() : 0;
    }
}
