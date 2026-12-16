package com.mediqueue.mediqueue.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.mediqueue.mediqueue.entity.ServiceType;

/** Staff console payload for one service queue and date. */
public record ServiceQueueView(
        Long queueId,
        String queueName,
        String queueCode,
        ServiceType serviceType,
        String branchName,
        String hospitalName,
        int averageServiceMinutes,
        LocalDate tokenDate,
        Instant serverTime,
        ServiceQueueSnapshot snapshot,
        ServiceTokenEntryView inService,
        ServiceTokenEntryView called,
        List<ServiceTokenEntryView> waitingQueue,
        List<ServiceTokenEntryView> recentlyClosed,
        boolean canCallNext,
        boolean canRecall,
        boolean canSkip,
        boolean canStartService,
        boolean canCompleteService) {
}
