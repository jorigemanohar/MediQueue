package com.mediqueue.mediqueue.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DepartmentRequest(
        @NotBlank(message = "Department name is required")
        @Size(max = 120, message = "Department name must be at most 120 characters")
        String name,

        @NotBlank(message = "Department code is required")
        @Size(max = 20, message = "Code must be at most 20 characters")
        @Pattern(regexp = "^[A-Za-z0-9-]{2,20}$", message = "Code must be 2-20 letters, digits or hyphens")
        String code,

        @Size(max = 1000, message = "Description must be at most 1000 characters")
        String description) {
}
