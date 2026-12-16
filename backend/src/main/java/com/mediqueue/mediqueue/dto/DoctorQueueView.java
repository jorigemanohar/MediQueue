package com.mediqueue.mediqueue.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record DoctorQueueView(
        Long doctorId,
        String doctorName,
        String specialization,
        String departmentName,
        String branchName,
        String hospitalName,
        int consultationDurationMinutes,
        LocalDate tokenDate,
        Instant serverTime,
        QueueSnapshot snapshot,
        QueueEntryView nowServing,
        QueueEntryView called,
        List<QueueEntryView> waitingQueue,
        List<QueueEntryView> notCheckedIn,
        List<QueueEntryView> recentlyClosed,
        List<QueueEventView> recentEvents,
        boolean canCallNext,
        boolean canRecall,
        boolean canSkip,
        boolean canStartConsultation,
        boolean canCompleteConsultation) {
}
