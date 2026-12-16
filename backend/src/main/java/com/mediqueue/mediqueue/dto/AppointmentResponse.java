package com.mediqueue.mediqueue.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

import com.mediqueue.mediqueue.entity.Appointment;
import com.mediqueue.mediqueue.entity.AppointmentStatus;
import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.User;

public record AppointmentResponse(
        Long id,
        Long patientId,
        String patientName,
        String patientPhone,
        Long doctorId,
        String doctorName,
        String doctorSpecialization,
        Long departmentId,
        String departmentName,
        Long branchId,
        String branchName,
        Long hospitalId,
        String hospitalName,
        Long scheduleId,
        LocalDate appointmentDate,
        LocalTime startTime,
        LocalTime endTime,
        AppointmentStatus status,
        String reason,
        String cancellationReason,
        Instant cancelledAt,
        boolean assistedBooking,
        String caregiverName,
        String caregiverRelationship,
        String caregiverPhone,
        Instant createdAt,
        Instant updatedAt) {

    public static AppointmentResponse from(Appointment appointment) {
        Patient patient = appointment.getPatient();
        User patientUser = patient.getUser();
        Doctor doctor = appointment.getDoctor();
        Department department = doctor.getDepartment();
        return new AppointmentResponse(
                appointment.getId(),
                patient.getId(),
                patientUser.getFullName(),
                patientUser.getPhone(),
                doctor.getId(),
                doctor.getUser().getFullName(),
                doctor.getSpecialization(),
                department.getId(),
                department.getName(),
                department.getBranch().getId(),
                department.getBranch().getName(),
                department.getBranch().getHospital().getId(),
                department.getBranch().getHospital().getName(),
                appointment.getSchedule() == null ? null : appointment.getSchedule().getId(),
                appointment.getAppointmentDate(),
                appointment.getStartTime(),
                appointment.getEndTime(),
                appointment.getStatus(),
                appointment.getReason(),
                appointment.getCancellationReason(),
                appointment.getCancelledAt(),
                appointment.isAssistedBooking(),
                appointment.getCaregiverName(),
                appointment.getCaregiverRelationship(),
                appointment.getCaregiverPhone(),
                appointment.getCreatedAt(),
                appointment.getUpdatedAt());
    }
}
