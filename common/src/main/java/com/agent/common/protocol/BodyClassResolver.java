package com.agent.common.protocol;

import com.agent.common.protocol.body.*;

/**
 * Maps message type bytes to the corresponding body POJO class.
 */
public final class BodyClassResolver {

    private BodyClassResolver() {}

    public static Class<?> resolve(byte type) {
        switch (type) {
            case MessageType.REGISTER_REQ:   return RegisterReqBody.class;
            case MessageType.REGISTER_RESP:  return RegisterRespBody.class;
            case MessageType.HEARTBEAT_REQ:  return HeartbeatBody.class;
            case MessageType.HEARTBEAT_RESP: return HeartbeatBody.class;
            case MessageType.TASK_DISPATCH:  return TaskDispatchBody.class;
            case MessageType.TASK_RESULT:    return TaskResultBody.class;
            case MessageType.TASK_STOP:      return TaskStopBody.class;
            case MessageType.STATUS_CHANGE:  return StatusChangeBody.class;
            default: return null;
        }
    }
}
