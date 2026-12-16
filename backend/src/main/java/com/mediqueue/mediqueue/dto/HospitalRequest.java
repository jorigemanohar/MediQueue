package com.mediqueue.mediqueue.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record HospitalRequest(
        @NotBlank(message = "Hospital name is required")
        @Size(max = 150, message = "Hospital name must be at most 150 characters")
        String name,

        @NotBlank(message = "Hospital code is required")
        @Size(max = 20, message = "Code must be at most 20 characters")
        @Pattern(regexp = "^[A-Za-z0-9-]{2,20}$", message = "Code must be 2-20 letters, digits or hyphens")
        String code,

        @Size(max = 1000, message = "Description must be at most 1000 characters")
        String description,

        @Size(max = 500, message = "Address must be at most 500 characters")
        String address,

        @Size(max = 100, message = "City must be at most 100 characters")
        String city,

        @Size(max = 100, message = "State must be at most 100 characters")
        String state,

        @Size(max = 20, message = "Phone must be at most 20 characters")
        @Pattern(regexp = "^$|^[0-9+() -]{7,20}$", message = "Phone number contains invalid characters")
        String phone,

        @Email(message = "Email must be a valid address")
        @Size(max = 254, message = "Email must be at most 254 characters")
        String email) {
}
