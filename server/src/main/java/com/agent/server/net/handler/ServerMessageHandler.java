package com.agent.server.net.handler;

import com.agent.common.protocol.Message;
import com.agent.common.protocol.MessageType;
import com.agent.common.protocol.body.*;
import com.agent.common.util.JsonUtil;
import com.agent.common.util.SequenceGenerator;
import com.agent.server.es.HeartbeatRepository;
import com.agent.server.manager.ClientManager;
import com.agent.server.manager.TaskManager;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.handler.timeout.IdleStateEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/**
 * Server-side message handler. Sharable — all per-channel state is accessed via ctx.
 * Dispatches messages based on type.
 */
@ChannelHandler.Sharable
public class ServerMessageHandler extends ChannelInboundHandlerAdapter {

    private static final Logger log = LoggerFactory.getLogger(ServerMessageHandler.class);

    private final ClientManager clientManager;
    private final TaskManager taskManager;
    private final HeartbeatRepository heartbeatRepository;
    private final SequenceGenerator sequenceGenerator = new SequenceGenerator();

    public ServerMessageHandler(ClientManager clientManager, TaskManager taskManager,
                                HeartbeatRepository heartbeatRepository) {
        this.clientManager = clientManager;
        this.taskManager = taskManager;
        this.heartbeatRepository = heartbeatRepository;
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        clientManager.unregisterClient(ctx.channel());
        log.debug("Channel inactive: {}", ctx.channel().id());
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) {
        if (!(msg instanceof Message)) {
            return;
        }

        Message message = (Message) msg;
        byte type = message.getType();

        switch (type) {
            case MessageType.REGISTER_REQ:
                handleRegisterReq(ctx, message);
                break;
            case MessageType.HEARTBEAT_REQ:
                handleHeartbeatReq(ctx, message);
                break;
            case MessageType.TASK_RESULT:
                handleTaskResult(ctx, message);
                break;
            case MessageType.TASK_DISPATCH:
                log.warn("Server received TASK_DISPATCH from {} - server should not receive dispatch messages",
                        ctx.channel().remoteAddress());
                break;
            case MessageType.TASK_STOP:
                log.warn("Server received TASK_STOP from {} - server should not receive stop messages",
                        ctx.channel().remoteAddress());
                break;
            default:
                log.warn("Unknown message type: {} from {}", MessageType.nameOf(type),
                        ctx.channel().remoteAddress());
                break;
        }
    }

    private void handleRegisterReq(ChannelHandlerContext ctx, Message message) {
        RegisterReqBody reqBody = null;
        if (message.hasBody()) {
            reqBody = JsonUtil.fromJson(message.getBody(), RegisterReqBody.class);
        }

        if (reqBody == null) {
            log.warn("REGISTER_REQ with empty body from {}", ctx.channel().remoteAddress());
            sendRegisterResp(ctx, null, 400, "Invalid register request");
            return;
        }

        String clientId = UUID.randomUUID().toString();
        clientManager.registerClient(ctx.channel(), reqBody, clientId);

        sendRegisterResp(ctx, clientId, 0, "OK");
    }

    private void sendRegisterResp(ChannelHandlerContext ctx, String clientId, int code, String messageText) {
        RegisterRespBody respBody = new RegisterRespBody(clientId, code, messageText);
        byte[] bodyBytes = JsonUtil.toJsonBytes(respBody);
        Message resp = new Message(MessageType.REGISTER_RESP, sequenceGenerator.next(), bodyBytes);
        ctx.writeAndFlush(resp);
    }

    private void handleHeartbeatReq(ChannelHandlerContext ctx, Message message) {
        HeartbeatBody heartbeatBody = null;
        if (message.hasBody()) {
            heartbeatBody = JsonUtil.fromJson(message.getBody(), HeartbeatBody.class);
        }

        if (heartbeatBody != null && heartbeatBody.getClientId() != null) {
            clientManager.updateHeartbeat(heartbeatBody.getClientId());

            // Save heartbeat data to ES
            try {
                heartbeatRepository.save(
                        heartbeatBody.getClientId(),
                        heartbeatBody.getTimestamp(),
                        heartbeatBody.getCpu(),
                        heartbeatBody.getMemory()
                );
            } catch (Exception e) {
                log.warn("Failed to save heartbeat to ES for client {}", heartbeatBody.getClientId(), e);
            }
        }

        // Send heartbeat response
        HeartbeatBody respBody = new HeartbeatBody();
        if (heartbeatBody != null) {
            respBody.setClientId(heartbeatBody.getClientId());
        }
        respBody.setTimestamp(System.currentTimeMillis());
        byte[] bodyBytes = JsonUtil.toJsonBytes(respBody);
        Message resp = new Message(MessageType.HEARTBEAT_RESP, sequenceGenerator.next(), bodyBytes);
        ctx.writeAndFlush(resp);

        log.debug("Heartbeat response sent to {}", ctx.channel().remoteAddress());
    }

    private void handleTaskResult(ChannelHandlerContext ctx, Message message) {
        if (!message.hasBody()) {
            log.warn("TASK_RESULT with empty body from {}", ctx.channel().remoteAddress());
            return;
        }

        TaskResultBody resultBody = JsonUtil.fromJson(message.getBody(), TaskResultBody.class);
        taskManager.handleTaskResult(resultBody);
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) {
        if (evt instanceof IdleStateEvent) {
            IdleStateEvent event = (IdleStateEvent) evt;
            if (event.state() == io.netty.handler.timeout.IdleState.READER_IDLE) {
                log.warn("Client timed out (reader idle): {}", ctx.channel().remoteAddress());
                ctx.close();
            }
        }
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.error("Exception caught in ServerMessageHandler from {}: {}",
                ctx.channel().remoteAddress(), cause.getMessage(), cause);
        ctx.close();
    }
}
