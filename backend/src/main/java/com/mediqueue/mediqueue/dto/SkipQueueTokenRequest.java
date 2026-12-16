package com.mediqueue.mediqueue.dto;

import jakarta.validation.constraints.Size;

public record SkipQueueTokenRequest(
        @Size(max = 200, message = "Reason must be at most 200 characters.")
        String reason) {
}
