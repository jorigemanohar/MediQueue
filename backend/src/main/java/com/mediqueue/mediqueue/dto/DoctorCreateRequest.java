package com.mediqueue.mediqueue.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DoctorCreateRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 120, message = "Full name must be at most 120 characters")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be a valid address")
        @Size(max = 254, message = "Email must be at most 254 characters")
        String email,

        @Size(max = 20, message = "Phone must be at most 20 characters")
        @Pattern(regexp = "^$|^[0-9+() -]{7,20}$", message = "Phone number contains invalid characters")
        String phone,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "Password must contain at least one letter and one number")
        String password,

        @NotNull(message = "Department is required")
        Long departmentId,

        @NotBlank(message = "Specialization is required")
        @Size(max = 150, message = "Specialization must be at most 150 characters")
        String specialization,

        @Size(max = 200, message = "Qualification must be at most 200 characters")
        String qualification,

        @Size(max = 60, message = "Registration number must be at most 60 characters")
        String registrationNumber,

        @NotNull(message = "Experience is required")
        @Min(value = 0, message = "Experience cannot be negative")
        @Max(value = 70, message = "Experience must be at most 70 years")
        Integer experienceYears,

        @NotNull(message = "Consultation fee is required")
        @DecimalMin(value = "0.00", message = "Consultation fee cannot be negative")
        @Digits(integer = 8, fraction = 2, message = "Consultation fee must have at most 8 digits and 2 decimals")
        BigDecimal consultationFee,

        @NotNull(message = "Consultation duration is required")
        @Min(value = 5, message = "Consultation duration must be at least 5 minutes")
        @Max(value = 120, message = "Consultation duration must be at most 120 minutes")
        Integer consultationDurationMinutes,

        @Size(max = 1000, message = "Bio must be at most 1000 characters")
        String bio) {
}
