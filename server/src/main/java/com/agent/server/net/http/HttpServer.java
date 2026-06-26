package com.agent.server.net.http;

import com.agent.server.config.ServerConfig;
import com.agent.server.manager.ClientManager;
import com.agent.server.manager.TaskManager;
import com.agent.server.manager.TemplateManager;
import com.agent.server.net.http.handler.ClientApiHandler;
import com.agent.server.net.http.handler.TaskApiHandler;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HttpServer {

    private static final Logger log = LoggerFactory.getLogger(HttpServer.class);

    private final ServerConfig config;
    private final ClientManager clientManager;
    private final TaskManager taskManager;
    private final TemplateManager templateManager;

    private EventLoopGroup group;
    private ChannelFuture bindFuture;

    public HttpServer(ServerConfig config, ClientManager clientManager, TaskManager taskManager,
                      TemplateManager templateManager) {
        this.config = config;
        this.clientManager = clientManager;
        this.taskManager = taskManager;
        this.templateManager = templateManager;
    }

    public void start() throws InterruptedException {
        group = new NioEventLoopGroup(1);

        HttpRouter router = new HttpRouter();

        // Register all API routes
        ClientApiHandler clientApiHandler = new ClientApiHandler(clientManager);
        clientApiHandler.registerRoutes(router);

        TaskApiHandler taskApiHandler = new TaskApiHandler(taskManager, templateManager);
        taskApiHandler.registerRoutes(router);

        ServerBootstrap bootstrap = new ServerBootstrap();
        bootstrap.group(group)
                .channel(NioServerSocketChannel.class)
                .option(ChannelOption.SO_BACKLOG, 128)
                .childHandler(new ChannelInitializer<SocketChannel>() {
                    @Override
                    protected void initChannel(SocketChannel ch) {
                        ch.pipeline()
                                .addLast(new HttpServerCodec())
                                .addLast(new HttpObjectAggregator(65536))
                                .addLast(router);
                    }
                });

        int httpPort = config.getHttpPort();
        bindFuture = bootstrap.bind(httpPort).sync();
        log.info("HttpServer started on port {}", httpPort);
    }

    public void shutdown() {
        if (bindFuture != null) {
            try {
                bindFuture.channel().close().sync();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (group != null) {
            group.shutdownGracefully();
        }
        log.info("HttpServer shut down");
    }
}
