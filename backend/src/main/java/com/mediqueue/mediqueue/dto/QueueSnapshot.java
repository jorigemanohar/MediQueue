package com.mediqueue.mediqueue.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Privacy-safe live queue snapshot pushed over WebSocket (and served by the public kiosk queue
 * endpoints). Contains no patient identity details.
 */
public record QueueSnapshot(
        String type,
        Long doctorId,
        String doctorName,
        String specialization,
        String departmentName,
        String branchName,
        String hospitalName,
        LocalDate tokenDate,
        Instant serverTime,
        QueueBoardItem nowServing,
        QueueBoardItem called,
        List<QueueBoardItem> queue,
        Counts counts,
        QueueLastEvent lastEvent) {

    public static final String EVENT_TYPE = "QUEUE_UPDATED";

    public record Counts(
            int notCheckedIn,
            int checkedIn,
            int waiting,
            int called,
            int inConsultation,
            int completed,
            int skipped,
            int cancelled,
            int noShow,
            int total) {
    }
}
