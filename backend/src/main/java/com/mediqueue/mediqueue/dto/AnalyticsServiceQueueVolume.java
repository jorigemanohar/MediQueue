package com.mediqueue.mediqueue.dto;

import com.mediqueue.mediqueue.entity.ServiceType;

public record AnalyticsServiceQueueVolume(
        Long queueId,
        String queueName,
        String queueCode,
        ServiceType serviceType,
        String branchName,
        String hospitalName,
        long issuedInRange,
        long completed,
        long skipped,
        long cancelled,
        long activeToday,
        double averageServiceMinutes) {
}
