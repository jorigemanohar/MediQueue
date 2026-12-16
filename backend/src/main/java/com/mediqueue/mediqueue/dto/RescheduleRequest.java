package com.mediqueue.mediqueue.dto;

import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.validation.constraints.NotNull;

public record RescheduleRequest(
        @NotNull(message = "Schedule is required.")
        Long scheduleId,

        @NotNull(message = "Appointment date is required.")
        LocalDate appointmentDate,

        @NotNull(message = "Start time is required.")
        LocalTime startTime) {
}
