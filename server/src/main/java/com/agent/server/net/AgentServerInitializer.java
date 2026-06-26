package com.agent.server.net;

import com.agent.common.protocol.Message;
import com.agent.common.protocol.MessageDecoder;
import com.agent.common.protocol.MessageEncoder;
import com.agent.server.config.ServerConfig;
import com.agent.server.net.handler.ServerMessageHandler;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import io.netty.handler.timeout.IdleStateHandler;

import java.util.concurrent.TimeUnit;

public class AgentServerInitializer extends ChannelInitializer<SocketChannel> {

    private final ServerConfig config;
    private final ServerMessageHandler serverMessageHandler;

    // Encoder is @Sharable — single instance is safe
    private static final MessageEncoder ENCODER = new MessageEncoder();
    // Decoder extends ByteToMessageDecoder which is NOT @Sharable — must be per-channel

    public AgentServerInitializer(ServerConfig config, ServerMessageHandler serverMessageHandler) {
        this.config = config;
        this.serverMessageHandler = serverMessageHandler;
    }

    @Override
    protected void initChannel(SocketChannel ch) {
        ch.pipeline()
                // Frame decoder: lengthFieldOffset=10, lengthFieldLength=4, lengthAdjustment=8, initialBytesToStrip=0
                .addLast(new LengthFieldBasedFrameDecoder(
                        Message.MAX_FRAME_LENGTH, 10, 4, 8, 0))
                // Message decoder (per-channel, not sharable)
                .addLast(new MessageDecoder())
                // Message encoder (shared)
                .addLast(ENCODER)
                // Idle state handler: reader idle = heartbeat timeout
                .addLast(new IdleStateHandler(config.getHeartbeatTimeoutSeconds(), 0, 0, TimeUnit.SECONDS))
                // Business handler (per-channel instance)
                .addLast(serverMessageHandler);
    }
}
