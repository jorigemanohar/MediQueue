package com.mediqueue.mediqueue.dto;

import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReceptionAppointmentRequest(
        @NotNull(message = "Patient is required.")
        Long patientId,

        @NotNull(message = "Doctor is required.")
        Long doctorId,

        @NotNull(message = "Schedule is required.")
        Long scheduleId,

        @NotNull(message = "Appointment date is required.")
        LocalDate appointmentDate,

        @NotNull(message = "Start time is required.")
        LocalTime startTime,

        @Size(max = 500, message = "Reason must be at most 500 characters.")
        String reason) {
}
