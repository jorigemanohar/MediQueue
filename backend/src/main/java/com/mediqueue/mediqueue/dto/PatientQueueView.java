package com.mediqueue.mediqueue.dto;

import java.time.LocalDate;

import com.mediqueue.mediqueue.entity.TokenSource;
import com.mediqueue.mediqueue.entity.TokenStatus;

public record PatientQueueView(
        Long tokenId,
        String tokenNumber,
        int sequenceNumber,
        TokenStatus status,
        TokenSource source,
        LocalDate tokenDate,
        Long doctorId,
        String doctorName,
        String specialization,
        String departmentName,
        String branchName,
        String hospitalName,
        boolean inLiveQueue,
        Integer patientsAhead,
        Integer estimatedWaitMinutes,
        int averageConsultationMinutes,
        String positionLabel,
        QueueSnapshot snapshot) {
}
