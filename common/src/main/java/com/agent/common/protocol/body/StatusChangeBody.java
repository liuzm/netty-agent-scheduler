package com.agent.common.protocol.body;

/**
 * Body for server → client STATUS_CHANGE (0x08).
 */
public class StatusChangeBody {

    private String action;   // PAUSE / RESUME

    public StatusChangeBody() {}

    public StatusChangeBody(String action) {
        this.action = action;
    }

    public String getAction()               { return action; }
    public void setAction(String a)         { this.action = a; }
}
