package com.agent.server.net.http.handler;

import com.agent.common.util.JsonUtil;
import com.agent.server.manager.ClientManager;
import com.agent.server.model.ClientInfo;
import com.agent.server.net.http.ApiResponse;
import com.agent.server.net.http.HttpRouter;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpMethod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

public class ClientApiHandler {

    private static final Logger log = LoggerFactory.getLogger(ClientApiHandler.class);

    private final ClientManager clientManager;

    public ClientApiHandler(ClientManager clientManager) {
        this.clientManager = clientManager;
    }

    public void registerRoutes(HttpRouter router) {
        router.register(HttpMethod.GET, "/api/clients", this::getClients);
        router.register(HttpMethod.GET, "/api/clients/{clientId}", this::getClient);
        router.register(HttpMethod.POST, "/api/clients/{clientId}/stop", this::stopClient);
    }

    /**
     * GET /api/clients - Returns list of all clients.
     */
    private String getClients(FullHttpRequest request, Map<String, String> pathVars) {
        java.util.List<ClientInfo> clients = clientManager.getAllClients();
        return JsonUtil.toJson(ApiResponse.success(clients));
    }

    /**
     * GET /api/clients/{clientId} - Returns single client detail.
     */
    private String getClient(FullHttpRequest request, Map<String, String> pathVars) {
        String clientId = pathVars.get("clientId");
        ClientInfo client = clientManager.getClient(clientId);
        if (client == null) {
            return JsonUtil.toJson(ApiResponse.error(404, "Client not found: " + clientId));
        }
        return JsonUtil.toJson(ApiResponse.success(client));
    }

    /**
     * POST /api/clients/{clientId}/stop - Kicks a client.
     */
    private String stopClient(FullHttpRequest request, Map<String, String> pathVars) {
        String clientId = pathVars.get("clientId");
        clientManager.kickClient(clientId);
        log.info("Client stop requested via API: {}", clientId);
        java.util.Map<String, Object> result = new java.util.HashMap<>();
        result.put("clientId", clientId);
        result.put("action", "stopped");
        return JsonUtil.toJson(ApiResponse.success(result));
    }
}
