package com.mediqueue.mediqueue.dto;

import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AppointmentBookRequest(
        @NotNull(message = "Doctor is required.")
        Long doctorId,

        @NotNull(message = "Schedule is required.")
        Long scheduleId,

        @NotNull(message = "Appointment date is required.")
        LocalDate appointmentDate,

        @NotNull(message = "Start time is required.")
        LocalTime startTime,

        @Size(max = 500, message = "Reason must be at most 500 characters.")
        String reason,

        Boolean bookedForSomeoneElse,

        @Size(max = 120, message = "Caregiver name must be at most 120 characters.")
        String caregiverName,

        @Size(max = 60, message = "Caregiver relationship must be at most 60 characters.")
        String caregiverRelationship,

        @Pattern(regexp = "^[0-9+() -]{7,20}$",
                message = "Caregiver phone must be 7-20 characters using digits, spaces, +, -, or parentheses.")
        String caregiverPhone) {

    public AppointmentBookRequest(Long doctorId, Long scheduleId, LocalDate appointmentDate,
                                  LocalTime startTime, String reason) {
        this(doctorId, scheduleId, appointmentDate, startTime, reason, null, null, null, null);
    }
}
