package com.agent.server.net.http;

import com.agent.common.util.JsonUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.handler.codec.http.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.BiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * HTTP router with path-variable support and CORS headers.
 * Sharable - can be used across multiple channels.
 */
@ChannelHandler.Sharable
public class HttpRouter extends ChannelInboundHandlerAdapter {

    private static final Logger log = LoggerFactory.getLogger(HttpRouter.class);

    /**
     * Route handler: takes the full request and extracted path variables,
     * returns a JSON response string.
     */
    @FunctionalInterface
    public interface RouteHandler extends BiFunction<FullHttpRequest, Map<String, String>, String> {
    }

    /**
     * Internal route entry with compiled regex for path matching.
     */
    private static class RouteEntry {
        final HttpMethod method;
        final Pattern pattern;
        final List<String> paramNames;
        final RouteHandler handler;

        RouteEntry(HttpMethod method, Pattern pattern, List<String> paramNames, RouteHandler handler) {
            this.method = method;
            this.pattern = pattern;
            this.paramNames = paramNames;
            this.handler = handler;
        }
    }

    private final List<RouteEntry> routes = new ArrayList<>();

    /**
     * Register a route handler for a specific HTTP method and path pattern.
     * Path patterns support {variable} placeholders, e.g. "/api/clients/{clientId}".
     */
    public void register(HttpMethod method, String pathPattern, RouteHandler handler) {
        List<String> paramNames = new ArrayList<>();
        String regex = Pattern.compile("\\{([^/]+)}")
                .matcher(pathPattern)
                .replaceAll(mr -> {
                    paramNames.add(mr.group(1));
                    return "([^/]+)";
                });
        Pattern pattern = Pattern.compile("^" + regex + "$");
        routes.add(new RouteEntry(method, pattern, paramNames, handler));
        log.info("Registered route: {} {}", method, pathPattern);
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) {
        if (!(msg instanceof FullHttpRequest)) {
            ctx.fireChannelRead(msg);
            return;
        }

        FullHttpRequest request = (FullHttpRequest) msg;
        String uri = request.uri();
        HttpMethod method = request.method();

        // Handle OPTIONS preflight
        if (method == HttpMethod.OPTIONS) {
            sendResponse(ctx, HttpResponseStatus.OK, "");
            return;
        }

        // Parse path (without query string)
        String path = uri;
        int queryIdx = uri.indexOf('?');
        if (queryIdx >= 0) {
            path = uri.substring(0, queryIdx);
        }

        // Match routes
        for (RouteEntry entry : routes) {
            if (entry.method != method) {
                continue;
            }
            Matcher matcher = entry.pattern.matcher(path);
            if (matcher.matches()) {
                Map<String, String> pathVars = new LinkedHashMap<>();
                for (int i = 0; i < entry.paramNames.size(); i++) {
                    pathVars.put(entry.paramNames.get(i), matcher.group(i + 1));
                }
                try {
                    String responseJson = entry.handler.apply(request, pathVars);
                    sendResponse(ctx, HttpResponseStatus.OK, responseJson);
                } catch (Exception e) {
                    log.error("Route handler error: {} {}", method, path, e);
                    ApiResponse errorResp = ApiResponse.error(500, "Internal server error: " + e.getMessage());
                    sendResponse(ctx, HttpResponseStatus.INTERNAL_SERVER_ERROR, JsonUtil.toJson(errorResp));
                }
                return;
            }
        }

        // No route matched
        ApiResponse notFound = ApiResponse.error(404, "Not found: " + method + " " + path);
        sendResponse(ctx, HttpResponseStatus.NOT_FOUND, JsonUtil.toJson(notFound));
    }

    private void sendResponse(ChannelHandlerContext ctx, HttpResponseStatus status, String json) {
        byte[] content = json.getBytes(StandardCharsets.UTF_8);
        FullHttpResponse response = new DefaultFullHttpResponse(
                HttpVersion.HTTP_1_1, status, Unpooled.copiedBuffer(content));

        response.headers()
                .set(HttpHeaderNames.CONTENT_TYPE, "application/json; charset=UTF-8")
                .set(HttpHeaderNames.CONTENT_LENGTH, content.length)
                .set(HttpHeaderNames.ACCESS_CONTROL_ALLOW_ORIGIN, "*")
                .set(HttpHeaderNames.ACCESS_CONTROL_ALLOW_METHODS, "GET, POST, PUT, DELETE, OPTIONS")
                .set(HttpHeaderNames.ACCESS_CONTROL_ALLOW_HEADERS, "Content-Type, Authorization");

        ctx.writeAndFlush(response);
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.error("Exception in HttpRouter", cause);
        ctx.close();
    }
}
