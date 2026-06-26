package com.agent.server.model;

public enum Priority {
    LOW(0),
    NORMAL(5),
    HIGH(10);

    private final int value;

    Priority(int value) {
        this.value = value;
    }

    public int getValue() {
        return value;
    }

    public static Priority fromValue(int v) {
        for (Priority p : values()) {
            if (p.value == v) {
                return p;
            }
        }
        return NORMAL;
    }
}
