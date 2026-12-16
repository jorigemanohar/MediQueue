package com.mediqueue.mediqueue.dto;

import java.time.Instant;

import com.mediqueue.mediqueue.entity.QueueEvent;
import com.mediqueue.mediqueue.entity.QueueEventType;
import com.mediqueue.mediqueue.entity.TokenStatus;

public record QueueEventView(
        Long id,
        QueueEventType eventType,
        String tokenNumber,
        int sequenceNumber,
        TokenStatus fromStatus,
        TokenStatus toStatus,
        String note,
        String actorName,
        String actorRole,
        Instant createdAt) {

    public static QueueEventView from(QueueEvent event) {
        return new QueueEventView(
                event.getId(),
                event.getEventType(),
                event.getTokenNumber(),
                event.getSequenceNumber(),
                event.getFromStatus(),
                event.getToStatus(),
                event.getNote(),
                event.getActor() == null ? null : event.getActor().getFullName(),
                event.getActorRole(),
                event.getCreatedAt());
    }
}
