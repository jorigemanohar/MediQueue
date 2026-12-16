package com.mediqueue.mediqueue.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

import com.mediqueue.mediqueue.entity.Appointment;
import com.mediqueue.mediqueue.entity.QueueToken;
import com.mediqueue.mediqueue.entity.TokenSource;
import com.mediqueue.mediqueue.entity.TokenStatus;

/**
 * Staff-facing queue entry with patient details. Never sent to the public kiosk or broadcast.
 */
public record QueueEntryView(
        Long tokenId,
        String tokenNumber,
        int sequenceNumber,
        TokenStatus status,
        TokenSource source,
        Long patientId,
        String patientName,
        String patientPhone,
        Long appointmentId,
        LocalDate appointmentDate,
        LocalTime appointmentStartTime,
        Instant checkedInAt,
        Instant calledAt,
        int callCount,
        boolean called,
        Instant consultationStartedAt,
        Instant consultationCompletedAt,
        Instant closedAt,
        String closeReason) {

    public static QueueEntryView from(QueueToken token) {
        Appointment appointment = token.getAppointment();
        boolean called = token.getStatus() == TokenStatus.CHECKED_IN && token.getCalledAt() != null;
        return new QueueEntryView(
                token.getId(),
                token.getTokenNumber(),
                token.getSequenceNumber(),
                token.getStatus(),
                token.getSource(),
                token.getPatient().getId(),
                token.getPatient().getUser().getFullName(),
                token.getPatient().getUser().getPhone(),
                appointment == null ? null : appointment.getId(),
                appointment == null ? null : appointment.getAppointmentDate(),
                appointment == null ? null : appointment.getStartTime(),
                token.getCheckedInAt(),
                token.getCalledAt(),
                token.getCallCount(),
                called,
                token.getConsultationStartedAt(),
                token.getConsultationCompletedAt(),
                token.getClosedAt(),
                token.getCloseReason());
    }
}
