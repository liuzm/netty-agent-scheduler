package com.agent.common.protocol;

/**
 * Core message envelope for the binary protocol.
 *
 * Wire format (big-endian):
 * ┌────────────┬──────────┬──────────┬──────────────┬──────────────┬──────────────┐
 * │ magic (4B) │ ver (1B) │ type(1B) │ seqId (4B)   │ bodyLen (4B) │ timestamp(8B)│
 * └────────────┘──────────┘──────────┘──────────────┘──────────────┘──────────────┘
 * │<---------------------- HEADER (22 bytes) ----------------------------------->│
 *
 * Magic: 0xCAFEBABE
 */
public class Message {

    public static final int MAGIC = 0xCAFEBABE;
    public static final byte VERSION = 0x01;

    /** Total header length in bytes: 4 + 1 + 1 + 4 + 4 + 8 = 22 */
    public static final int HEADER_LENGTH = 22;

    /** Maximum frame length: 1 MB */
    public static final int MAX_FRAME_LENGTH = 1024 * 1024;

    private byte type;
    private int sequenceId;
    private byte[] body;   // raw JSON bytes, may be null for ack-only messages

    // ── constructors ──────────────────────────────────────────────

    public Message() {}

    public Message(byte type, int sequenceId, byte[] body) {
        this.type = type;
        this.sequenceId = sequenceId;
        this.body = body;
    }

    public Message(byte type, int sequenceId) {
        this(type, sequenceId, null);
    }

    // ── getters / setters ─────────────────────────────────────────

    public byte getType()                { return type; }
    public void setType(byte type)       { this.type = type; }
    public int getSequenceId()           { return sequenceId; }
    public void setSequenceId(int id)    { this.sequenceId = id; }
    public byte[] getBody()              { return body; }
    public void setBody(byte[] body)     { this.body = body; }

    public boolean hasBody() {
        return body != null && body.length > 0;
    }

    @Override
    public String toString() {
        return "Message{type=" + MessageType.nameOf(type)
                + ", seqId=" + sequenceId
                + ", bodyLen=" + (body != null ? body.length : 0) + "}";
    }
}
