package com.agent.common.protocol;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.ByteToMessageDecoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Decodes raw bytes into a {@link Message}. Assumes the upstream
 * {@code LengthFieldBasedFrameDecoder} has already assembled a complete frame.
 *
 * We read the header fields directly from the ByteBuf and extract the body.
 */
public class MessageDecoder extends ByteToMessageDecoder {

    private static final Logger log = LoggerFactory.getLogger(MessageDecoder.class);

    @Override
    protected void decode(ChannelHandlerContext ctx, ByteBuf in, List<Object> out) {
        // Wait until we have at least the full header
        if (in.readableBytes() < Message.HEADER_LENGTH) {
            return;
        }

        in.markReaderIndex();

        int magic = in.readInt();
        if (magic != Message.MAGIC) {
            log.error("Invalid magic: 0x{}, expected 0x{}", Integer.toHexString(magic), Integer.toHexString(Message.MAGIC));
            ctx.close();
            return;
        }

        byte version = in.readByte();
        if (version != Message.VERSION) {
            log.warn("Version mismatch: {} (expected {}), proceeding anyway", version, Message.VERSION);
        }

        byte type    = in.readByte();
        int  seqId   = in.readInt();
        int  bodyLen = in.readInt();
        long timestamp = in.readLong();

        // Guard against unreasonable body lengths
        if (bodyLen < 0 || bodyLen > Message.MAX_FRAME_LENGTH - Message.HEADER_LENGTH) {
            log.error("Invalid body length: {}", bodyLen);
            ctx.close();
            return;
        }

        // Read body, if present
        byte[] body = null;
        if (bodyLen > 0) {
            if (in.readableBytes() < bodyLen) {
                in.resetReaderIndex();
                return;
            }
            body = new byte[bodyLen];
            in.readBytes(body);
        }

        Message msg = new Message(type, seqId, body);
        out.add(msg);

        log.debug("Decoded: type={} seqId={} bodyLen={}",
                MessageType.nameOf(type), seqId, bodyLen);
    }
}
