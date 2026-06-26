package com.agent.common.protocol;

import com.agent.common.util.JsonUtil;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToByteEncoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Encodes a {@link Message} into its wire format.
 *
 * Wire layout (big-endian):
 * ┌──────────────┬──────────┬───────────┬───────────┬─────────────┬──────────────┐
 * │ magic   (4B) │ ver (1B) │ type (1B) │ seqId(4B) │ bodyLen (4B)│ timestamp(8B)│
 * └──────────────┴──────────┴───────────┴───────────┴─────────────┴──────────────┘
 * │<────────────────────────── HEADER  (22 B) ─────────────────────────────────>│
 * │<──────── bodyLen bytes (JSON) ──────────────────────────────────────────────>│
 */
@ChannelHandler.Sharable
public class MessageEncoder extends MessageToByteEncoder<Message> {

    private static final Logger log = LoggerFactory.getLogger(MessageEncoder.class);

    @Override
    protected void encode(ChannelHandlerContext ctx, Message msg, ByteBuf out) {
        // Convert body object to JSON bytes (caller must have set body already)
        byte[] body = msg.getBody();
        int bodyLen = (body != null) ? body.length : 0;

        // Write header
        out.writeInt(Message.MAGIC);
        out.writeByte(Message.VERSION);
        out.writeByte(msg.getType());
        out.writeInt(msg.getSequenceId());
        out.writeInt(bodyLen);
        out.writeLong(System.currentTimeMillis());

        // Write body
        if (bodyLen > 0) {
            out.writeBytes(body);
        }

        log.debug("Encoded: type={} seqId={} bodyLen={} totalLen={}",
                MessageType.nameOf(msg.getType()), msg.getSequenceId(), bodyLen, 22 + bodyLen);
    }
}
