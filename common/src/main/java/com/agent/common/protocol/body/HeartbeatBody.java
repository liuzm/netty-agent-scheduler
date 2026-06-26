package com.agent.common.protocol.body;

/**
 * Body for client → server HEARTBEAT_REQ (0x03),
 * and   server → client HEARTBEAT_RESP (0x04).
 */
public class HeartbeatBody {

    private String clientId;
    private long timestamp;
    private double cpu;      // CPU usage 0-100
    private double memory;   // memory usage 0-100

    public HeartbeatBody() {}

    public HeartbeatBody(String clientId, long timestamp) {
        this.clientId = clientId;
        this.timestamp = timestamp;
    }

    public String getClientId()             { return clientId; }
    public void setClientId(String id)      { this.clientId = id; }
    public long getTimestamp()              { return timestamp; }
    public void setTimestamp(long ts)       { this.timestamp = ts; }
    public double getCpu()                  { return cpu; }
    public void setCpu(double cpu)          { this.cpu = cpu; }
    public double getMemory()               { return memory; }
    public void setMemory(double mem)       { this.memory = mem; }
}
