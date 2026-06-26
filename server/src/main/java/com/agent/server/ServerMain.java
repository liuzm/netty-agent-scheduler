package com.agent.server;

import com.agent.server.config.ServerConfig;
import com.agent.server.es.*;
import com.agent.server.manager.ClientManager;
import com.agent.server.manager.TaskManager;
import com.agent.server.manager.TemplateManager;
import com.agent.server.net.AgentServer;
import com.agent.server.net.AgentServerInitializer;
import com.agent.server.net.handler.ServerMessageHandler;
import com.agent.server.net.http.HttpServer;
import co.elastic.clients.elasticsearch.ElasticsearchClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ServerMain {

    private static final Logger log = LoggerFactory.getLogger(ServerMain.class);

    public static void main(String[] args) throws Exception {
        log.info("Starting Netty Agent Scheduler Server...");

        // 1. Load configuration
        ServerConfig config = new ServerConfig();
        log.info("Config loaded: tcpPort={}, httpPort={}, esHost={}:{}",
                config.getTcpPort(), config.getHttpPort(), config.getEsHost(), config.getEsPort());

        // 2. Create ES client and repositories
        EsClientFactory esFactory = new EsClientFactory();
        ElasticsearchClient esClient = null;
        TaskRepository taskRepository = null;
        TaskExecutionRepository taskExecutionRepository = null;
        HeartbeatRepository heartbeatRepository = null;

        try {
            esClient = esFactory.createClient(config.getEsHost(), config.getEsPort(),
                    config.getEsUsername(), config.getEsPassword());
            taskRepository = new TaskRepository(esClient);
            taskExecutionRepository = new TaskExecutionRepository(esClient);
            heartbeatRepository = new HeartbeatRepository(esClient);
            log.info("Elasticsearch connected");
        } catch (Exception e) {
            log.warn("Failed to connect to Elasticsearch, running without ES persistence", e);
        }

        // 3. Create managers
        ClientManager clientManager = new ClientManager();
        TemplateManager templateManager = new TemplateManager();
        TaskManager taskManager = new TaskManager(clientManager, taskRepository, taskExecutionRepository);

        // 4. Create message handler
        ServerMessageHandler messageHandler = new ServerMessageHandler(
                clientManager, taskManager, heartbeatRepository);

        // 5. Create server initializer
        AgentServerInitializer initializer = new AgentServerInitializer(config, messageHandler);

        // 6. Start TCP server
        AgentServer agentServer = new AgentServer(config, initializer);
        agentServer.start();

        // 7. Start HTTP server
        HttpServer httpServer = new HttpServer(config, clientManager, taskManager, templateManager);
        httpServer.start();

        // 8. Register shutdown hook
        final EsClientFactory finalEsFactory = esFactory;
        final AgentServer finalAgentServer = agentServer;
        final HttpServer finalHttpServer = httpServer;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutting down...");
            finalHttpServer.shutdown();
            finalAgentServer.shutdown();
            finalEsFactory.close();
            log.info("Server stopped");
        }));

        log.info("Server started successfully");
        log.info("TCP server listening on port {}", config.getTcpPort());
        log.info("HTTP server listening on port {}", config.getHttpPort());

        // 9. Block until closed
        agentServer.blockUntilClosed();
    }
}
