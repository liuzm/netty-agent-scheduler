package com.agent.common.protocol;

/**
 * Message type constants for the custom binary protocol.
 * Message header: magic(4B) + version(1B) + type(1B) + sequenceId(4B) + bodyLength(4B) + timestamp(8B)
 */
public final class MessageType {

    public static final byte REGISTER_REQ      = (byte) 0x01; // client -> server: register request
    public static final byte REGISTER_RESP     = (byte) 0x02; // server -> client: register response
    public static final byte HEARTBEAT_REQ     = (byte) 0x03; // client -> server: ping
    public static final byte HEARTBEAT_RESP    = (byte) 0x04; // server -> client: pong
    public static final byte TASK_DISPATCH     = (byte) 0x05; // server -> client: dispatch a task
    public static final byte TASK_RESULT       = (byte) 0x06; // client -> server: report task result
    public static final byte TASK_STOP         = (byte) 0x07; // server -> client: stop task
    public static final byte STATUS_CHANGE     = (byte) 0x08; // server -> client: pause / resume

    private MessageType() {}

    public static String nameOf(byte type) {
        switch (type) {
            case REGISTER_REQ:   return "REGISTER_REQ";
            case REGISTER_RESP:  return "REGISTER_RESP";
            case HEARTBEAT_REQ:  return "HEARTBEAT_REQ";
            case HEARTBEAT_RESP: return "HEARTBEAT_RESP";
            case TASK_DISPATCH:  return "TASK_DISPATCH";
            case TASK_RESULT:    return "TASK_RESULT";
            case TASK_STOP:      return "TASK_STOP";
            case STATUS_CHANGE:  return "STATUS_CHANGE";
            default:             return "UNKNOWN(" + type + ")";
        }
    }
}
