package com.mediqueue.mediqueue.entity;

public enum ServiceTokenStatus {
    WAITING,
    CALLED,
    IN_SERVICE,
    COMPLETED,
    SKIPPED,
    CANCELLED;

    public boolean isClosed() {
        return this == COMPLETED || this == SKIPPED || this == CANCELLED;
    }
}
