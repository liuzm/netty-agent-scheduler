package com.agent.client;

import com.agent.client.config.ClientConfig;
import com.agent.client.executor.TaskExecutorRegistry;
import com.agent.client.executor.impl.*;
import com.agent.client.net.AgentClient;
import io.netty.channel.ChannelFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ClientMain {

    private static final Logger log = LoggerFactory.getLogger(ClientMain.class);

    private static final int MAX_CONNECT_RETRIES = 10;
    private static final long RETRY_DELAY_MS = 5000;

    public static void main(String[] args) throws Exception {
        log.info("Starting Agent Client...");

        // 1. Load configuration
        ClientConfig config = new ClientConfig();
        log.info("Config loaded: server={}:{}, heartbeatInterval={}s",
                config.getServerHost(), config.getServerPort(), config.getHeartbeatInterval());

        // 2. Create executor registry and register built-in executors
        TaskExecutorRegistry executorRegistry = new TaskExecutorRegistry();
        executorRegistry.register(new SimulatedAgentExecutor());
        executorRegistry.register(new HttpAgentExecutor());
        executorRegistry.register(new ShellScriptExecutor());
        executorRegistry.register(new JsoupAgentExecutor());
        log.info("Registered {} task executors: {}", executorRegistry.all().size(), executorRegistry.types());

        // 3. Create client
        AgentClient client = new AgentClient(config, executorRegistry);

        // 4. Connect with retry
        boolean connected = false;
        for (int i = 0; i < MAX_CONNECT_RETRIES; i++) {
            try {
                ChannelFuture future = client.connect();
                connected = true;
                log.info("Client connected to {}:{}", config.getServerHost(), config.getServerPort());
                break;
            } catch (Exception e) {
                log.error("Connection attempt {}/{} failed: {}", i + 1, MAX_CONNECT_RETRIES, e.getMessage());
                if (i < MAX_CONNECT_RETRIES - 1) {
                    log.info("Retrying in {} seconds...", RETRY_DELAY_MS / 1000);
                    Thread.sleep(RETRY_DELAY_MS);
                }
            }
        }

        if (!connected) {
            log.error("Failed to connect after {} attempts, exiting", MAX_CONNECT_RETRIES);
            System.exit(1);
        }

        // 5. Register shutdown hook
        AgentClient finalClient = client;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutting down client...");
            finalClient.shutdown();
            log.info("Client stopped");
        }));

        // 6. Block until connection is closed
        ChannelFuture closeFuture = client.closeFuture();
        if (closeFuture != null) {
            closeFuture.sync();
        }

        log.info("Client exited");
    }
}
