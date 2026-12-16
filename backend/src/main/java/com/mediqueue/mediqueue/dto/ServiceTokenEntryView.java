package com.mediqueue.mediqueue.dto;

import java.time.Instant;
import java.time.LocalDate;

import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.ServiceQueue;
import com.mediqueue.mediqueue.entity.ServiceToken;
import com.mediqueue.mediqueue.entity.ServiceTokenStatus;
import com.mediqueue.mediqueue.entity.ServiceType;

/**
 * Staff and doctor facing service token entry with patient details. Never sent to the public
 * kiosk display or broadcast over WebSocket.
 */
public record ServiceTokenEntryView(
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
        Long patientId,
        String patientName,
        String patientPhone,
        String serviceName,
        String notes,
        String doctorName,
        Long appointmentId,
        LocalDate tokenDate,
        Instant calledAt,
        int callCount,
        Instant serviceStartedAt,
        Instant completedAt,
        Instant closedAt,
        String closeReason,
        Instant createdAt) {

    public static ServiceTokenEntryView from(ServiceToken token) {
        ServiceQueue queue = token.getQueue();
        Doctor doctor = token.getDoctor();
        return new ServiceTokenEntryView(
                token.getId(),
                token.getTokenNumber(),
                token.getSequenceNumber(),
                token.getStatus(),
                queue.getId(),
                queue.getName(),
                queue.getCode(),
                queue.getServiceType(),
                queue.getBranch().getName(),
                queue.getBranch().getHospital().getName(),
                token.getPatient().getId(),
                token.getPatient().getUser().getFullName(),
                token.getPatient().getUser().getPhone(),
                token.getServiceName(),
                token.getNotes(),
                doctor == null ? null : doctor.getUser().getFullName(),
                token.getAppointment() == null ? null : token.getAppointment().getId(),
                token.getTokenDate(),
                token.getCalledAt(),
                token.getCallCount(),
                token.getServiceStartedAt(),
                token.getCompletedAt(),
                token.getClosedAt(),
                token.getCloseReason(),
                token.getCreatedAt());
    }
}
