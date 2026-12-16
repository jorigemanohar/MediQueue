package com.mediqueue.mediqueue.dto;

import java.time.LocalDate;

import com.mediqueue.mediqueue.entity.ServiceType;

/** One row on the service staff board: a service queue with today's (or a date's) token counts. */
public record ServiceQueueSummary(
        Long queueId,
        String queueName,
        String queueCode,
        ServiceType serviceType,
        String branchName,
        String hospitalName,
        LocalDate tokenDate,
        int averageServiceMinutes,
        int waiting,
        int called,
        int inService,
        int completed,
        int skipped,
        int cancelled,
        int total) {
}
