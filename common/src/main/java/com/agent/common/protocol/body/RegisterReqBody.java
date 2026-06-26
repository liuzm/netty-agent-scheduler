package com.agent.common.protocol.body;

/**
 * Body for client → server REGISTER_REQ (0x01).
 */
public class RegisterReqBody {

    private String host;
    private int port;
    private String hostname;

    public RegisterReqBody() {}

    public RegisterReqBody(String host, int port, String hostname) {
        this.host = host;
        this.port = port;
        this.hostname = hostname;
    }

    public String getHost()             { return host; }
    public void setHost(String host)    { this.host = host; }
    public int getPort()                { return port; }
    public void setPort(int port)       { this.port = port; }
    public String getHostname()         { return hostname; }
    public void setHostname(String h)   { this.hostname = h; }
}
