package com.mediqueue.mediqueue.dto;

import java.time.Instant;
import java.util.Map;

public record HealthResponse(
        String status,
        String application,
        String version,
        Instant timestamp,
        Map<String, ServiceStatus> components) {

    public record ServiceStatus(String status, String detail) {
    }
}
