package com.agent.server.model;

public class ClientInfo {

    private String clientId;
    private String host;
    private int port;
    private String hostname;
    private ClientStatus status;
    private String currentTaskId;
    private long registerTime;
    private long lastHeartbeat;

    public ClientInfo() {}

    public ClientInfo(String clientId, String host, int port, String hostname,
                      ClientStatus status, String currentTaskId,
                      long registerTime, long lastHeartbeat) {
        this.clientId = clientId;
        this.host = host;
        this.port = port;
        this.hostname = hostname;
        this.status = status;
        this.currentTaskId = currentTaskId;
        this.registerTime = registerTime;
        this.lastHeartbeat = lastHeartbeat;
    }

    public String getClientId() { return clientId; }
    public void setClientId(String clientId) { this.clientId = clientId; }

    public String getHost() { return host; }
    public void setHost(String host) { this.host = host; }

    public int getPort() { return port; }
    public void setPort(int port) { this.port = port; }

    public String getHostname() { return hostname; }
    public void setHostname(String hostname) { this.hostname = hostname; }

    public ClientStatus getStatus() { return status; }
    public void setStatus(ClientStatus status) { this.status = status; }

    public String getCurrentTaskId() { return currentTaskId; }
    public void setCurrentTaskId(String currentTaskId) { this.currentTaskId = currentTaskId; }

    public long getRegisterTime() { return registerTime; }
    public void setRegisterTime(long registerTime) { this.registerTime = registerTime; }

    public long getLastHeartbeat() { return lastHeartbeat; }
    public void setLastHeartbeat(long lastHeartbeat) { this.lastHeartbeat = lastHeartbeat; }

    @Override
    public String toString() {
        return "ClientInfo{clientId='" + clientId + "', host='" + host + "', port=" + port
                + ", hostname='" + hostname + "', status=" + status
                + ", currentTaskId='" + currentTaskId + "'}";
    }
}
