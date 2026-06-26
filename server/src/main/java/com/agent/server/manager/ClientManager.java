package com.agent.server.manager;

import com.agent.common.protocol.Message;
import com.agent.common.protocol.MessageType;
import com.agent.common.protocol.body.RegisterReqBody;
import com.agent.common.protocol.body.TaskStopBody;
import com.agent.common.util.JsonUtil;
import com.agent.common.util.SequenceGenerator;
import com.agent.server.model.ClientInfo;
import com.agent.server.model.ClientStatus;
import io.netty.channel.Channel;
import io.netty.channel.ChannelId;
import io.netty.channel.group.ChannelGroup;
import io.netty.channel.group.DefaultChannelGroup;
import io.netty.util.concurrent.GlobalEventExecutor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ClientManager {

    private static final Logger log = LoggerFactory.getLogger(ClientManager.class);

    private final ConcurrentHashMap<String, ClientInfo> clientsById = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<ChannelId, String> channelToClientId = new ConcurrentHashMap<>();
    private final ChannelGroup allChannels = new DefaultChannelGroup(GlobalEventExecutor.INSTANCE);
    private final SequenceGenerator sequenceGenerator = new SequenceGenerator();

    /**
     * Register a new client. Generates a UUID clientId, creates ClientInfo, and tracks the channel.
     *
     * @return the newly generated clientId
     */
    public String registerClient(Channel channel, RegisterReqBody reqBody, String clientId) {
        if (clientId == null || clientId.isEmpty()) {
            clientId = UUID.randomUUID().toString();
        }

        long now = System.currentTimeMillis();
        ClientInfo clientInfo = new ClientInfo(
                clientId,
                reqBody.getHost(),
                reqBody.getPort(),
                reqBody.getHostname(),
                ClientStatus.ONLINE,
                null,
                now,
                now
        );

        clientsById.put(clientId, clientInfo);
        channelToClientId.put(channel.id(), clientId);
        allChannels.add(channel);

        log.info("Client registered: {} (host={}, port={}, hostname={})",
                clientId, reqBody.getHost(), reqBody.getPort(), reqBody.getHostname());
        return clientId;
    }

    /**
     * Unregister a client by marking it offline. Keeps the ClientInfo for history.
     */
    public void unregisterClient(Channel channel) {
        if (channel == null) return;

        String clientId = channelToClientId.remove(channel.id());
        if (clientId != null) {
            ClientInfo clientInfo = clientsById.get(clientId);
            if (clientInfo != null) {
                clientInfo.setStatus(ClientStatus.OFFLINE);
                clientInfo.setCurrentTaskId(null);
                log.info("Client unregistered: {}", clientId);
            }
        }
        allChannels.remove(channel);
    }

    /**
     * Update the last heartbeat timestamp for a client.
     */
    public void updateHeartbeat(String clientId) {
        ClientInfo clientInfo = clientsById.get(clientId);
        if (clientInfo != null) {
            clientInfo.setLastHeartbeat(System.currentTimeMillis());
        }
    }

    public ClientInfo getClient(String clientId) {
        return clientsById.get(clientId);
    }

    public ClientInfo getClientByChannel(ChannelId channelId) {
        String clientId = channelToClientId.get(channelId);
        return clientId != null ? clientsById.get(clientId) : null;
    }

    public List<ClientInfo> getAllClients() {
        return new ArrayList<>(clientsById.values());
    }

    public List<ClientInfo> getOnlineClients() {
        List<ClientInfo> online = new ArrayList<>();
        for (ClientInfo c : clientsById.values()) {
            if (c.getStatus() == ClientStatus.ONLINE) {
                online.add(c);
            }
        }
        return online;
    }

    /**
     * Find an idle ONLINE client that has no current task assigned.
     * Prefers clients that are ONLINE (not BUSY).
     */
    public ClientInfo getIdleClient() {
        for (ClientInfo c : clientsById.values()) {
            if (c.getStatus() == ClientStatus.ONLINE && c.getCurrentTaskId() == null) {
                return c;
            }
        }
        return null;
    }

    /**
     * Assign a task to a client. Sets currentTaskId and changes status to BUSY.
     */
    public void assignTask(String clientId, String taskId) {
        ClientInfo clientInfo = clientsById.get(clientId);
        if (clientInfo != null) {
            clientInfo.setCurrentTaskId(taskId);
            clientInfo.setStatus(ClientStatus.BUSY);
            log.info("Assigned task {} to client {}", taskId, clientId);
        }
    }

    /**
     * Release a client's current task. Clears currentTaskId and sets status to ONLINE.
     */
    public void releaseTask(String clientId) {
        ClientInfo clientInfo = clientsById.get(clientId);
        if (clientInfo != null) {
            clientInfo.setCurrentTaskId(null);
            clientInfo.setStatus(ClientStatus.ONLINE);
            log.info("Released client {} from task", clientId);
        }
    }

    /**
     * Forcefully kick a client. Sends TASK_STOP, then closes the channel.
     */
    public void kickClient(String clientId) {
        ClientInfo clientInfo = clientsById.get(clientId);
        if (clientInfo == null) {
            log.warn("Attempted to kick unknown client: {}", clientId);
            return;
        }

        // Find the channel for this client
        Channel targetChannel = null;
        for (Channel channel : allChannels) {
            String cid = channelToClientId.get(channel.id());
            if (clientId.equals(cid)) {
                targetChannel = channel;
                break;
            }
        }

        if (targetChannel != null) {
            String currentTaskId = clientInfo.getCurrentTaskId();
            if (currentTaskId != null) {
                TaskStopBody stopBody = new TaskStopBody(currentTaskId, null, "Kicked by admin");
                byte[] bodyBytes = JsonUtil.toJsonBytes(stopBody);
                Message stopMsg = new Message(MessageType.TASK_STOP, sequenceGenerator.next(), bodyBytes);
                targetChannel.writeAndFlush(stopMsg);
            }
            targetChannel.close();
            log.info("Kicked client: {}", clientId);
        }
        unregisterClient(targetChannel);
    }

    /**
     * Send a message to a specific client by clientId.
     */
    public void sendToClient(String clientId, Message msg) {
        Channel targetChannel = null;
        for (Channel channel : allChannels) {
            String cid = channelToClientId.get(channel.id());
            if (clientId.equals(cid)) {
                targetChannel = channel;
                break;
            }
        }
        if (targetChannel != null && targetChannel.isActive()) {
            targetChannel.writeAndFlush(msg);
        } else {
            log.warn("Cannot send to client {}: channel not active", clientId);
        }
    }

    /**
     * Broadcast a message to all connected channels.
     */
    public void broadcast(Message msg) {
        allChannels.writeAndFlush(msg);
    }

    public int getOnlineCount() {
        int count = 0;
        for (ClientInfo c : clientsById.values()) {
            if (c.getStatus() == ClientStatus.ONLINE) {
                count++;
            }
        }
        return count;
    }

    public int getBusyCount() {
        int count = 0;
        for (ClientInfo c : clientsById.values()) {
            if (c.getStatus() == ClientStatus.BUSY) {
                count++;
            }
        }
        return count;
    }
}
