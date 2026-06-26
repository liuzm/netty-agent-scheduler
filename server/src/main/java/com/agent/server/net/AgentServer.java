package com.agent.server.net;

import com.agent.server.config.ServerConfig;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AgentServer {

    private static final Logger log = LoggerFactory.getLogger(AgentServer.class);

    private final ServerConfig config;
    private final AgentServerInitializer serverInitializer;

    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private ChannelFuture bindFuture;

    public AgentServer(ServerConfig config, AgentServerInitializer serverInitializer) {
        this.config = config;
        this.serverInitializer = serverInitializer;
    }

    public void start() throws InterruptedException {
        int bossThreads = config.getBossThreads();
        int workerThreads = config.getWorkerThreads();

        bossGroup = new NioEventLoopGroup(bossThreads);
        workerGroup = (workerThreads > 0) ? new NioEventLoopGroup(workerThreads) : new NioEventLoopGroup();

        ServerBootstrap bootstrap = new ServerBootstrap();
        bootstrap.group(bossGroup, workerGroup)
                .channel(NioServerSocketChannel.class)
                .option(ChannelOption.SO_BACKLOG, 1024)
                .childOption(ChannelOption.SO_KEEPALIVE, true)
                .childOption(ChannelOption.TCP_NODELAY, true)
                .childHandler(serverInitializer);

        int tcpPort = config.getTcpPort();
        bindFuture = bootstrap.bind(tcpPort).sync();
        log.info("AgentServer started on TCP port {}", tcpPort);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutdown hook triggered, closing AgentServer...");
            shutdown();
        }));
    }

    public void shutdown() {
        if (bindFuture != null) {
            try {
                bindFuture.channel().close().sync();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("Interrupted while closing server channel", e);
            }
        }
        if (bossGroup != null) {
            bossGroup.shutdownGracefully();
        }
        if (workerGroup != null) {
            workerGroup.shutdownGracefully();
        }
        log.info("AgentServer shut down");
    }

    public void blockUntilClosed() throws InterruptedException {
        if (bindFuture != null) {
            bindFuture.channel().closeFuture().sync();
        }
    }
}
