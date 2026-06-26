package com.agent.common.protocol.body;

/**
 * Body for server → client REGISTER_RESP (0x02).
 */
public class RegisterRespBody {

    private String clientId;
    private int code;       // 0=success, 非0=error
    private String message;

    public RegisterRespBody() {}

    public RegisterRespBody(String clientId, int code, String message) {
        this.clientId = clientId;
        this.code = code;
        this.message = message;
    }

    public String getClientId()             { return clientId; }
    public void setClientId(String id)      { this.clientId = id; }
    public int getCode()                    { return code; }
    public void setCode(int code)           { this.code = code; }
    public String getMessage()              { return message; }
    public void setMessage(String msg)      { this.message = msg; }
}
