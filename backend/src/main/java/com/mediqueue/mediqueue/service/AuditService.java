package com.mediqueue.mediqueue.service;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mediqueue.mediqueue.entity.AuditLog;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.repository.AuditLogRepository;

@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);
    private static final int MAX_DETAILS_LENGTH = 4000;

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    public AuditService(AuditLogRepository auditLogRepository, ObjectMapper objectMapper) {
        this.auditLogRepository = auditLogRepository;
        this.objectMapper = objectMapper;
    }

    public void record(User actor, String action, String entityType, String entityId,
                       Map<String, Object> details, String ipAddress) {
        try {
            AuditLog entry = new AuditLog();
            entry.setUser(actor);
            entry.setAction(action);
            entry.setEntityType(entityType);
            entry.setEntityId(entityId);
            entry.setIpAddress(ipAddress);
            if (details != null && !details.isEmpty()) {
                String json = objectMapper.writeValueAsString(details);
                entry.setDetails(json.length() > MAX_DETAILS_LENGTH ? json.substring(0, MAX_DETAILS_LENGTH) : json);
            }
            auditLogRepository.save(entry);
        } catch (Exception ex) {
            log.warn("Failed to record audit log action={}: {}", action, ex.getMessage());
        }
    }
}
