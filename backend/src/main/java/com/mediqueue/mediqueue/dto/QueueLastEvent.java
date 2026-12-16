package com.mediqueue.mediqueue.dto;

import java.time.Instant;

import com.mediqueue.mediqueue.entity.QueueEvent;
import com.mediqueue.mediqueue.entity.QueueEventType;

public record QueueLastEvent(
        Long id,
        QueueEventType eventType,
        String tokenNumber,
        Instant createdAt) {

    public static QueueLastEvent from(QueueEvent event) {
        if (event == null) {
            return null;
        }
        return new QueueLastEvent(event.getId(), event.getEventType(), event.getTokenNumber(), event.getCreatedAt());
    }
}
