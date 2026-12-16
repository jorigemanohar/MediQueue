package com.mediqueue.mediqueue.dto;

import java.time.LocalDate;

import com.mediqueue.mediqueue.entity.Gender;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProfileUpdateRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 120, message = "Full name must be at most 120 characters")
        String fullName,

        @Size(max = 20, message = "Phone must be at most 20 characters")
        @Pattern(regexp = "^$|^[0-9+() -]{7,20}$", message = "Phone number contains invalid characters")
        String phone,

        @Past(message = "Date of birth must be in the past")
        LocalDate dateOfBirth,

        Gender gender,

        @Pattern(regexp = "^$|^(A|B|AB|O)[+-]$", message = "Blood group must be one of A+, A-, B+, B-, AB+, AB-, O+, O-")
        String bloodGroup,

        @Size(max = 500, message = "Address must be at most 500 characters")
        String address,

        @Size(max = 120, message = "Emergency contact name must be at most 120 characters")
        String emergencyContactName,

        @Size(max = 20, message = "Emergency contact phone must be at most 20 characters")
        @Pattern(regexp = "^$|^[0-9+() -]{7,20}$", message = "Emergency contact phone contains invalid characters")
        String emergencyContactPhone) {
}
