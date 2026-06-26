package com.agent.common.util;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread-safe sequence ID generator wrapping an {@link AtomicInteger}.
 */
public class SequenceGenerator {

    private final AtomicInteger seq = new AtomicInteger(0);

    public int next() {
        return seq.incrementAndGet() & 0x7FFFFFFF; // positive 31-bit
    }

    public int current() {
        return seq.get();
    }
}
