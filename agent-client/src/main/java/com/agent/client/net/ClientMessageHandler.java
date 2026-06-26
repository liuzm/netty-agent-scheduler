package com.agent.client.net;

import com.agent.client.config.ClientConfig;
import com.agent.client.executor.TaskContext;
import com.agent.client.executor.TaskExecutor;
import com.agent.client.executor.TaskExecutorRegistry;
import com.agent.client.executor.TaskResult;
import com.agent.common.protocol.Message;
import com.agent.common.protocol.MessageType;
import com.agent.common.protocol.body.*;
import com.agent.common.util.JsonUtil;
import com.agent.common.util.SequenceGenerator;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.handler.timeout.IdleStateEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ClientMessageHandler extends ChannelInboundHandlerAdapter {

    private static final Logger log = LoggerFactory.getLogger(ClientMessageHandler.class);

    private final AgentClient client;
    private final ClientConfig config;
    private final TaskExecutorRegistry executorRegistry;
    private final SequenceGenerator sequenceGenerator = new SequenceGenerator();

    /** Thread pool for executing agent tasks */
    private final ExecutorService taskExecutor = Executors.newCachedThreadPool();

    /** Reference to the current running task context, for cancellation */
    private volatile TaskContext currentTaskCtx;

    public ClientMessageHandler(AgentClient client, ClientConfig config,
                                 TaskExecutorRegistry executorRegistry) {
        this.client = client;
        this.config = config;
        this.executorRegistry = executorRegistry;
    }

    // ─── channel lifecycle ─────────────────────────────────

    @Override
    public void channelActive(ChannelHandlerContext ctx) {
        log.info("Channel active, sending registration to {}", ctx.channel().remoteAddress());

        InetSocketAddress localAddr = (InetSocketAddress) ctx.channel().localAddress();
        String host = localAddr.getHostString();
        int port = localAddr.getPort();
        String hostname = AgentClient.getLocalHostname();

        RegisterReqBody reqBody = new RegisterReqBody(host, port, hostname);
        byte[] bodyBytes = JsonUtil.toJsonBytes(reqBody);
        Message msg = new Message(MessageType.REGISTER_REQ, sequenceGenerator.next(), bodyBytes);
        ctx.writeAndFlush(msg);
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        log.warn("Channel inactive, triggering reconnect...");
        client.onDisconnected();
    }

    // ─── message dispatch ──────────────────────────────────

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) {
        if (!(msg instanceof Message)) return;
        Message message = (Message) msg;

        switch (message.getType()) {
            case MessageType.REGISTER_RESP:  handleRegisterResp(ctx, message); break;
            case MessageType.HEARTBEAT_RESP: handleHeartbeatResp(ctx, message); break;
            case MessageType.TASK_DISPATCH:  handleTaskDispatch(ctx, message); break;
            case MessageType.TASK_STOP:      handleTaskStop(ctx, message);      break;
            case MessageType.STATUS_CHANGE:  handleStatusChange(ctx, message);  break;
            default:
                log.debug("Received message type: {}", MessageType.nameOf(message.getType()));
        }
    }

    // ─── register / heartbeat ──────────────────────────────

    private void handleRegisterResp(ChannelHandlerContext ctx, Message message) {
        if (!message.hasBody()) { log.warn("REGISTER_RESP empty"); return; }
        RegisterRespBody resp = JsonUtil.fromJson(message.getBody(), RegisterRespBody.class);
        if (resp.getCode() == 0) {
            client.setClientId(resp.getClientId());
            log.info("Registered as client {}", resp.getClientId());
            client.scheduleHeartbeat(config);
        } else {
            log.error("Registration failed: code={}, message={}", resp.getCode(), resp.getMessage());
        }
    }

    private void handleHeartbeatResp(ChannelHandlerContext ctx, Message message) {
        log.debug("Heartbeat response received");
    }

    // ─── task dispatch (core) ──────────────────────────────

    private void handleTaskDispatch(ChannelHandlerContext ctx, Message message) {
        if (!message.hasBody()) { log.warn("TASK_DISPATCH empty"); return; }

        TaskDispatchBody body = JsonUtil.fromJson(message.getBody(), TaskDispatchBody.class);
        log.info("Received task: taskId={}, name={}, executionId={}, targetUrl={}",
                body.getTaskId(), body.getName(), body.getExecutionId(), body.getTargetUrl());

        // Resolve executor type from config JSON (default: "simulated")
        String executorType = resolveExecutorType(body.getConfig());
        TaskExecutor executor = executorRegistry.get(executorType);

        log.info("Dispatching task '{}' to executor '{}' ({})",
                body.getName(), executorType, executor.name());

        taskExecutor.submit(() -> {
            long startTime = System.currentTimeMillis();
            TaskContext ctxTask = new TaskContext(
                    body.getTaskId(),
                    body.getExecutionId(),
                    body.getName(),
                    body.getConfig(),
                    body.getTargetUrl(),
                    body.getCron(),
                    body.getPriority(),
                    executorType,
                    startTime
            );
            ctxTask.onProgress(progress -> log.debug("[{}] Progress: {}", body.getTaskId(), progress));
            this.currentTaskCtx = ctxTask;

            TaskResult result;
            try {
                result = executor.execute(ctxTask);
            } catch (InterruptedException e) {
                // Executor was interrupted → treat as cancelled
                log.warn("Task {} interrupted by cancellation", body.getTaskId());
                result = TaskResult.cancelled(body.getTaskId(), body.getExecutionId(),
                        client.getClientId(), "Interrupted", startTime, System.currentTimeMillis());
            } catch (Exception e) {
                log.error("Task {} execution error", body.getTaskId(), e);
                result = TaskResult.failure(body.getTaskId(), body.getExecutionId(),
                        client.getClientId(), e.getMessage(), startTime, System.currentTimeMillis());
            } finally {
                this.currentTaskCtx = null;
            }

            // Fill in clientId if the executor didn't
            String cid = result.getClientId() != null ? result.getClientId() : client.getClientId();
            TaskResultBody resultBody = new TaskResultBody(
                    result.getTaskId(), result.getExecutionId(),
                    cid != null ? cid : "unknown",
                    result.getStatus(), result.getResult(), result.getErrorMsg(),
                    result.getStartTime(), result.getEndTime()
            );
            byte[] bodyBytes = JsonUtil.toJsonBytes(resultBody);
            Message resultMsg = new Message(MessageType.TASK_RESULT, sequenceGenerator.next(), bodyBytes);
            sendMessage(ctx, resultMsg);

            log.info("Task {} completed: status={}, executor={}",
                    body.getTaskId(), result.getStatus(), executorType);
        });
    }

    // ─── task stop ─────────────────────────────────────────

    private void handleTaskStop(ChannelHandlerContext ctx, Message message) {
        if (!message.hasBody()) { log.warn("TASK_STOP empty"); return; }
        TaskStopBody stopBody = JsonUtil.fromJson(message.getBody(), TaskStopBody.class);
        log.info("Received stop command: taskId={}, executionId={}, reason={}",
                stopBody.getTaskId(), stopBody.getExecutionId(), stopBody.getReason());

        TaskContext ctxTask = this.currentTaskCtx;
        if (ctxTask != null) {
            ctxTask.cancel();
            log.info("Cancelled running task: {}", stopBody.getTaskId());
        } else {
            log.debug("No running task to cancel for {}", stopBody.getTaskId());
        }
    }

    // ─── status change ─────────────────────────────────────

    private void handleStatusChange(ChannelHandlerContext ctx, Message message) {
        if (message.hasBody()) {
            StatusChangeBody statusBody = JsonUtil.fromJson(message.getBody(), StatusChangeBody.class);
            log.info("Received status change: action={}", statusBody.getAction());
        }
    }

    // ─── helpers ───────────────────────────────────────────

    /**
     * Extract the {@code "executor"} field from the task config JSON.
     * Defaults to {@link TaskExecutorRegistry#DEFAULT_TYPE}.
     */
    private String resolveExecutorType(String configJson) {
        if (configJson == null || configJson.isEmpty()) return TaskExecutorRegistry.DEFAULT_TYPE;
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> configMap = JsonUtil.fromJson(configJson, Map.class);
            Object execType = configMap.get("executor");
            return execType != null ? execType.toString() : TaskExecutorRegistry.DEFAULT_TYPE;
        } catch (Exception e) {
            log.warn("Failed to parse config JSON for executor type: {}", e.getMessage());
            return TaskExecutorRegistry.DEFAULT_TYPE;
        }
    }

    private void sendMessage(ChannelHandlerContext ctx, Message msg) {
        if (ctx.channel().isActive()) {
            ctx.writeAndFlush(msg);
        }
    }

    // ─── idle heartbeat ────────────────────────────────────

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) {
        if (evt instanceof IdleStateEvent) {
            IdleStateEvent event = (IdleStateEvent) evt;
            if (event.state() == io.netty.handler.timeout.IdleState.WRITER_IDLE) {
                if (client.getClientId() != null) {
                    HeartbeatBody body = new HeartbeatBody(client.getClientId(), System.currentTimeMillis());
                    body.setCpu(Math.random() * 100);
                    body.setMemory(Math.random() * 100);
                    byte[] bodyBytes = JsonUtil.toJsonBytes(body);
                    Message heartbeat = new Message(MessageType.HEARTBEAT_REQ, sequenceGenerator.next(), bodyBytes);
                    ctx.writeAndFlush(heartbeat);
                    log.debug("Heartbeat sent on writer idle");
                }
            }
        }
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.error("Exception in client handler: {}", cause.getMessage(), cause);
        ctx.close();
    }
}
