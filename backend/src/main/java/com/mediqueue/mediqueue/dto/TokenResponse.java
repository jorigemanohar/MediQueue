package com.mediqueue.mediqueue.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

import com.mediqueue.mediqueue.entity.Appointment;
import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.QueueToken;
import com.mediqueue.mediqueue.entity.TokenSource;
import com.mediqueue.mediqueue.entity.TokenStatus;
import com.mediqueue.mediqueue.entity.User;

public record TokenResponse(
        Long id,
        String tokenNumber,
        int sequenceNumber,
        LocalDate tokenDate,
        TokenSource source,
        TokenStatus status,
        Long appointmentId,
        LocalDate appointmentDate,
        LocalTime appointmentStartTime,
        LocalTime appointmentEndTime,
        Long patientId,
        String patientName,
        String patientPhone,
        Long doctorId,
        String doctorName,
        String doctorSpecialization,
        String departmentName,
        String branchName,
        String hospitalName,
        Instant checkedInAt,
        Instant calledAt,
        int callCount,
        Instant consultationStartedAt,
        Instant consultationCompletedAt,
        Instant closedAt,
        String closeReason,
        Instant createdAt,
        Instant updatedAt) {

    public static TokenResponse from(QueueToken token) {
        Patient patient = token.getPatient();
        User patientUser = patient.getUser();
        Doctor doctor = token.getDoctor();
        Department department = doctor.getDepartment();
        Appointment appointment = token.getAppointment();
        return new TokenResponse(
                token.getId(),
                token.getTokenNumber(),
                token.getSequenceNumber(),
                token.getTokenDate(),
                token.getSource(),
                token.getStatus(),
                appointment == null ? null : appointment.getId(),
                appointment == null ? null : appointment.getAppointmentDate(),
                appointment == null ? null : appointment.getStartTime(),
                appointment == null ? null : appointment.getEndTime(),
                patient.getId(),
                patientUser.getFullName(),
                patientUser.getPhone(),
                doctor.getId(),
                doctor.getUser().getFullName(),
                doctor.getSpecialization(),
                department.getName(),
                department.getBranch().getName(),
                department.getBranch().getHospital().getName(),
                token.getCheckedInAt(),
                token.getCalledAt(),
                token.getCallCount(),
                token.getConsultationStartedAt(),
                token.getConsultationCompletedAt(),
                token.getClosedAt(),
                token.getCloseReason(),
                token.getCreatedAt(),
                token.getUpdatedAt());
    }
}
