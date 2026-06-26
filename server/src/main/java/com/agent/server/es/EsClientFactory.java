package com.agent.server.es;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.json.jackson.JacksonJsonpMapper;
import co.elastic.clients.transport.rest_client.RestClientTransport;
import com.agent.common.util.JsonUtil;
import org.apache.http.HttpHost;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.client.CredentialsProvider;
import org.apache.http.impl.client.BasicCredentialsProvider;
import org.elasticsearch.client.RestClient;
import org.elasticsearch.client.RestClientBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

/**
 * Elasticsearch 8.x client factory using the new Java API Client.
 */
public class EsClientFactory {

    private static final Logger log = LoggerFactory.getLogger(EsClientFactory.class);

    private ElasticsearchClient client;
    private RestClient restClient;

    public EsClientFactory() {}

    /**
     * Create a client without authentication.
     */
    public EsClientFactory(String host, int port) {
        createClient(host, port, null, null);
    }

    /**
     * Create a client with optional basic authentication.
     */
    public EsClientFactory(String host, int port, String username, String password) {
        createClient(host, port, username, password);
    }

    public ElasticsearchClient createClient(String host, int port) {
        return createClient(host, port, null, null);
    }

    public ElasticsearchClient createClient(String host, int port, String username, String password) {
        if (this.client != null) {
            return this.client;
        }

        RestClientBuilder builder = RestClient.builder(new HttpHost(host, port, "http"));

        // Configure basic auth if credentials provided
        if (username != null && !username.isEmpty()) {
            CredentialsProvider cp = new BasicCredentialsProvider();
            cp.setCredentials(AuthScope.ANY, new UsernamePasswordCredentials(username, password));
            builder.setHttpClientConfigCallback(hcb ->
                hcb.setDefaultCredentialsProvider(cp)
            );
            log.info("Elasticsearch client configured with basic auth: user={}", username);
        } else {
            log.info("Elasticsearch client configured without authentication");
        }

        this.restClient = builder.build();

        RestClientTransport transport = new RestClientTransport(
                restClient,
                new JacksonJsonpMapper(JsonUtil.getMapper())
        );

        this.client = new ElasticsearchClient(transport);
        log.info("Elasticsearch 8.x client created: {}:{}", host, port);

        ensureIndices();

        return this.client;
    }

    /**
     * Ensure all required indices exist with proper mappings.
     */
    private void ensureIndices() {
        String[] indices = {"agent_tasks", "agent_task_executions", "agent_heartbeats"};
        for (String index : indices) {
            try {
                boolean exists = client.indices().exists(e -> e.index(index)).value();
                if (!exists) {
                    client.indices().create(c -> c.index(index));
                    log.info("Created ES index: {}", index);
                }
            } catch (IOException e) {
                log.error("Failed to create ES index: {}", index, e);
            }
        }
    }

    public ElasticsearchClient getClient() {
        return client;
    }

    public void close() {
        if (restClient != null) {
            try {
                restClient.close();
                log.info("Elasticsearch client closed");
            } catch (IOException e) {
                log.error("Error closing Elasticsearch client", e);
            }
        }
    }
}
