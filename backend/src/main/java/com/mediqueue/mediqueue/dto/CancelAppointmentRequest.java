package com.mediqueue.mediqueue.dto;

import jakarta.validation.constraints.Size;

public record CancelAppointmentRequest(
        @Size(max = 500, message = "Cancellation reason must be at most 500 characters.")
        String reason) {
}
