package com.mediqueue.mediqueue.dto;

import com.mediqueue.mediqueue.entity.AppointmentStatus;

import jakarta.validation.constraints.NotNull;

public record AppointmentStatusUpdateRequest(
        @NotNull(message = "Status is required.")
        AppointmentStatus status) {
}
