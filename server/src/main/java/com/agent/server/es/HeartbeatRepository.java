package com.agent.server.es;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Heartbeat repository for Elasticsearch 8.x using the Java API Client.
 */
public class HeartbeatRepository {

    private static final Logger log = LoggerFactory.getLogger(HeartbeatRepository.class);
    private static final String INDEX = "agent_heartbeats";

    private final ElasticsearchClient client;

    public HeartbeatRepository(ElasticsearchClient client) {
        this.client = client;
    }

    public void save(String clientId, long timestamp, double cpu, double memory) throws IOException {
        Map<String, Object> doc = new HashMap<>();
        doc.put("clientId", clientId);
        doc.put("timestamp", timestamp);
        doc.put("cpu", cpu);
        doc.put("memory", memory);

        client.index(i -> i
                .index(INDEX)
                .id(UUID.randomUUID().toString())
                .document(doc)
        );
        log.debug("Heartbeat saved: clientId={}, cpu={}, memory={}", clientId, cpu, memory);
    }
}
