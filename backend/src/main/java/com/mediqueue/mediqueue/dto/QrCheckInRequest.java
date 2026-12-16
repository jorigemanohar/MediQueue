package com.mediqueue.mediqueue.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record QrCheckInRequest(
        @NotBlank(message = "QR payload is required.")
        @Size(max = 512, message = "QR payload must be at most 512 characters.")
        String qrPayload) {
}
