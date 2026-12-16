package com.mediqueue.mediqueue.dto;

import java.time.Instant;
import java.time.LocalDate;

import com.mediqueue.mediqueue.entity.ServiceTokenStatus;
import com.mediqueue.mediqueue.entity.ServiceType;

/** Patient-facing view of one of the patient's own laboratory or pharmacy service tokens. */
public record PatientServiceTokenView(
        Long tokenId,
        String tokenNumber,
        int sequenceNumber,
        ServiceTokenStatus status,
        Long queueId,
        String queueName,
        String queueCode,
        ServiceType serviceType,
        String branchName,
        String hospitalName,
        String serviceName,
        String notes,
        String doctorName,
        LocalDate tokenDate,
        boolean activeInQueue,
        Integer patientsAhead,
        Integer estimatedWaitMinutes,
        int averageServiceMinutes,
        String positionLabel,
        Instant calledAt,
        int callCount,
        Instant serviceStartedAt,
        Instant completedAt,
        Instant closedAt,
        String closeReason,
        Instant createdAt) {
}
