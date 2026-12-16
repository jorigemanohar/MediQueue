package com.mediqueue.mediqueue.dto;

import com.mediqueue.mediqueue.entity.ServiceType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ServiceOrderRequest(
        @NotNull(message = "Patient is required.")
        Long patientId,

        @NotNull(message = "Service type is required.")
        ServiceType serviceType,

        @NotBlank(message = "Service name is required.")
        @Size(max = 160, message = "Service name must be at most 160 characters.")
        String serviceName,

        @Size(max = 500, message = "Notes must be at most 500 characters.")
        String notes) {
}
