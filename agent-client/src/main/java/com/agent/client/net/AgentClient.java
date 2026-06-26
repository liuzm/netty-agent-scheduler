package com.agent.client.net;

import com.agent.client.config.ClientConfig;
import com.agent.client.executor.TaskExecutorRegistry;
import com.agent.common.protocol.Message;
import com.agent.common.protocol.MessageType;
import com.agent.common.protocol.body.HeartbeatBody;
import com.agent.common.util.JsonUtil;
import com.agent.common.util.SequenceGenerator;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioSocketChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetAddress;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public class AgentClient {

    private static final Logger log = LoggerFactory.getLogger(AgentClient.class);

    private static final long INITIAL_RECONNECT_DELAY_SEC = 3;
    private static final long MAX_RECONNECT_DELAY_SEC = 60;
    private static final long RECONNECT_BACKOFF_FACTOR = 2;

    private final ClientConfig config;
    private final TaskExecutorRegistry executorRegistry;
    private final SequenceGenerator sequenceGenerator = new SequenceGenerator();

    private EventLoopGroup group;
    private Channel channel;
    private String clientId;
    private volatile boolean shutdown;

    private ScheduledExecutorService heartbeatScheduler;
    private ScheduledFuture<?> heartbeatFuture;

    /** Reconnect state */
    private final AtomicBoolean reconnecting = new AtomicBoolean(false);
    private final AtomicInteger reconnectAttempts = new AtomicInteger(0);
    private ScheduledFuture<?> reconnectFuture;

    public AgentClient(ClientConfig config, TaskExecutorRegistry executorRegistry) {
        this.config = config;
        this.executorRegistry = executorRegistry;
    }

    public String getClientId() {
        return clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public Channel getChannel() {
        return channel;
    }

    public ChannelFuture connect() throws InterruptedException {
        // Shut down old event-loop group if reconnecting
        if (group != null) {
            group.shutdownGracefully(1, 3, TimeUnit.SECONDS);
        }
        group = new NioEventLoopGroup(1);

        Bootstrap bootstrap = new Bootstrap();
        bootstrap.group(group)
                .channel(NioSocketChannel.class)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 5000)
                .option(ChannelOption.SO_KEEPALIVE, true)
                .handler(new AgentClientInitializer(this, config, executorRegistry));

        ChannelFuture future = bootstrap.connect(config.getServerHost(), config.getServerPort()).sync();
        this.channel = future.channel();
        log.info("Connected to server {}:{}", config.getServerHost(), config.getServerPort());
        return future;
    }

    public void sendMessage(Message msg) {
        if (channel != null && channel.isActive()) {
            channel.writeAndFlush(msg);
        } else {
            log.warn("Cannot send message: channel is not active");
        }
    }

    /**
     * Start periodic heartbeat sending.
     */
    public void scheduleHeartbeat(ClientConfig config) {
        if (heartbeatScheduler != null) {
            heartbeatScheduler.shutdown();
        }
        heartbeatScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "heartbeat-sender");
            t.setDaemon(true);
            return t;
        });

        heartbeatFuture = heartbeatScheduler.scheduleWithFixedDelay(() -> {
            try {
                if (channel != null && channel.isActive() && clientId != null) {
                    HeartbeatBody body = new HeartbeatBody(clientId, System.currentTimeMillis());
                    body.setCpu(getCpuUsage());
                    body.setMemory(getMemoryUsage());
                    byte[] bodyBytes = JsonUtil.toJsonBytes(body);
                    Message msg = new Message(MessageType.HEARTBEAT_REQ, sequenceGenerator.next(), bodyBytes);
                    channel.writeAndFlush(msg);
                    log.debug("Heartbeat sent for client {}", clientId);
                }
            } catch (Exception e) {
                log.error("Failed to send heartbeat", e);
            }
        }, config.getHeartbeatInterval(), config.getHeartbeatInterval(), TimeUnit.SECONDS);
    }

    public void stopHeartbeat() {
        if (heartbeatFuture != null) {
            heartbeatFuture.cancel(false);
        }
        if (heartbeatScheduler != null) {
            heartbeatScheduler.shutdown();
        }
    }

    public void shutdown() {
        this.shutdown = true;
        stopHeartbeat();
        if (reconnectFuture != null) {
            reconnectFuture.cancel(false);
        }
        if (channel != null) {
            channel.close();
        }
        if (group != null) {
            group.shutdownGracefully();
        }
        log.info("AgentClient shut down");
    }

    public ChannelFuture closeFuture() {
        if (channel != null) {
            return channel.closeFuture();
        }
        return null;
    }

    // ─── reconnection ──────────────────────────────────────

    /**
     * Called by the handler when the channel goes inactive.
     * Stops heartbeat, clears clientId, starts the reconnect loop.
     */
    public void onDisconnected() {
        stopHeartbeat();
        this.clientId = null;
        this.channel = null;
        startReconnect();
    }

    private void startReconnect() {
        if (shutdown) return;
        if (!reconnecting.compareAndSet(false, true)) {
            log.debug("Reconnect already in progress");
            return;
        }
        log.info("Starting reconnect loop to {}:{}", config.getServerHost(), config.getServerPort());
        scheduleReconnectAttempt();
    }

    private void scheduleReconnectAttempt() {
        if (shutdown) {
            reconnecting.set(false);
            return;
        }

        long delay = Math.min(
                INITIAL_RECONNECT_DELAY_SEC * (long) Math.pow(RECONNECT_BACKOFF_FACTOR, reconnectAttempts.get()),
                MAX_RECONNECT_DELAY_SEC);
        int attempt = reconnectAttempts.incrementAndGet();

        log.info("Reconnect attempt #{} in {}s", attempt, delay);

        // Must have an EventLoopGroup to schedule — if group was shut down, we need a fresh one
        if (group == null || group.isShuttingDown() || group.isShutdown()) {
            group = new NioEventLoopGroup(1);
        }

        if (reconnectFuture != null) {
            reconnectFuture.cancel(false);
        }
        reconnectFuture = group.next().schedule(() -> {
            if (shutdown) {
                reconnecting.set(false);
                return;
            }
            log.info("Trying reconnect #{} ...", attempt);
            try {
                connect();
                reconnectAttempts.set(0);
                reconnecting.set(false);
                log.info("Reconnect #{} successful", attempt);
            } catch (Exception e) {
                log.warn("Reconnect #{} failed: {}", attempt, e.getMessage());
                scheduleReconnectAttempt();
            }
        }, delay, TimeUnit.SECONDS);
    }

    /**
     * Get local hostname for registration.
     */
    public static String getLocalHostname() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            return "unknown";
        }
    }

    private double getCpuUsage() {
        // Simplified - in production, use OperatingSystemMXBean
        return Math.random() * 100;
    }

    private double getMemoryUsage() {
        return Math.random() * 100;
    }
}
