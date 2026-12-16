package com.mediqueue.mediqueue.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.mediqueue.mediqueue.entity.ServiceType;

/**
 * Privacy-safe service queue snapshot pushed over WebSocket and served by the public service
 * queue display endpoint. Contains no patient identity details.
 */
public record ServiceQueueSnapshot(
        String type,
        Long queueId,
        String queueName,
        String queueCode,
        ServiceType serviceType,
        String branchName,
        String hospitalName,
        LocalDate tokenDate,
        Instant serverTime,
        ServiceBoardItem inService,
        ServiceBoardItem called,
        List<ServiceBoardItem> queue,
        Counts counts) {

    public static final String EVENT_TYPE = "SERVICE_QUEUE_UPDATED";

    public record Counts(
            int waiting,
            int called,
            int inService,
            int completed,
            int skipped,
            int cancelled,
            int total) {
    }
}
