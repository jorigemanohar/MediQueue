package com.mediqueue.mediqueue.dto;

import java.time.Instant;
import java.time.LocalDate;

import com.mediqueue.mediqueue.entity.Gender;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.User;

public record PatientProfileResponse(
        Long userId,
        String email,
        String fullName,
        String phone,
        LocalDate dateOfBirth,
        Gender gender,
        String bloodGroup,
        String address,
        String emergencyContactName,
        String emergencyContactPhone,
        Instant createdAt,
        Instant updatedAt) {

    public static PatientProfileResponse from(Patient patient) {
        User user = patient.getUser();
        return new PatientProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getPhone(),
                patient.getDateOfBirth(),
                patient.getGender(),
                patient.getBloodGroup(),
                patient.getAddress(),
                patient.getEmergencyContactName(),
                patient.getEmergencyContactPhone(),
                patient.getCreatedAt(),
                patient.getUpdatedAt());
    }
}
