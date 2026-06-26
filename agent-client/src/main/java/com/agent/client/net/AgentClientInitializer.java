package com.agent.client.net;

import com.agent.client.config.ClientConfig;
import com.agent.client.executor.TaskExecutorRegistry;
import com.agent.common.protocol.Message;
import com.agent.common.protocol.MessageDecoder;
import com.agent.common.protocol.MessageEncoder;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import io.netty.handler.timeout.IdleStateHandler;

import java.util.concurrent.TimeUnit;

public class AgentClientInitializer extends ChannelInitializer<SocketChannel> {

    private final AgentClient client;
    private final ClientConfig config;
    private final TaskExecutorRegistry executorRegistry;

    // Encoder is @Sharable — single instance is safe
    private static final MessageEncoder ENCODER = new MessageEncoder();
    // Decoder extends ByteToMessageDecoder which is NOT @Sharable — must be per-channel

    public AgentClientInitializer(AgentClient client, ClientConfig config,
                                     TaskExecutorRegistry executorRegistry) {
        this.client = client;
        this.config = config;
        this.executorRegistry = executorRegistry;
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
                // Idle state handler: writer idle = need to send heartbeat
                .addLast(new IdleStateHandler(0, 30, 0, TimeUnit.SECONDS))
                // Business handler
                .addLast(new ClientMessageHandler(client, config, executorRegistry));
    }
}
