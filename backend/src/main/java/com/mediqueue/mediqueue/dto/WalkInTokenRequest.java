package com.mediqueue.mediqueue.dto;

import jakarta.validation.constraints.NotNull;

public record WalkInTokenRequest(
        @NotNull(message = "Patient is required.")
        Long patientId,

        @NotNull(message = "Doctor is required.")
        Long doctorId) {
}
