package com.mediqueue.mediqueue.dto;

import java.time.Instant;

import com.mediqueue.mediqueue.entity.AuditLog;
import com.mediqueue.mediqueue.entity.User;

public record AuditLogResponse(
        Long id,
        Long userId,
        String userEmail,
        String action,
        String entityType,
        String entityId,
        String details,
        String ipAddress,
        Instant createdAt) {

    public static AuditLogResponse from(AuditLog log) {
        User user = log.getUser();
        return new AuditLogResponse(
                log.getId(),
                user != null ? user.getId() : null,
                user != null ? user.getEmail() : null,
                log.getAction(),
                log.getEntityType(),
                log.getEntityId(),
                log.getDetails(),
                log.getIpAddress(),
                log.getCreatedAt());
    }
}
