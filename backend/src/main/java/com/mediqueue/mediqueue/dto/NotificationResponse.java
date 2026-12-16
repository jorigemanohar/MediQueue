package com.mediqueue.mediqueue.dto;

import java.time.Instant;

import com.mediqueue.mediqueue.entity.Notification;
import com.mediqueue.mediqueue.entity.NotificationType;

public record NotificationResponse(
        Long id,
        NotificationType type,
        String category,
        String title,
        String message,
        String link,
        String entityType,
        String entityId,
        boolean read,
        Instant readAt,
        Instant createdAt) {

    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getType(),
                notification.getType().category(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getLink(),
                notification.getEntityType(),
                notification.getEntityId(),
                notification.isRead(),
                notification.getReadAt(),
                notification.getCreatedAt());
    }
}
