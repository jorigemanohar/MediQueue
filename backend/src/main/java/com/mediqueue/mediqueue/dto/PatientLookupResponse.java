package com.mediqueue.mediqueue.dto;

import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.User;

public record PatientLookupResponse(
        Long patientId,
        String fullName,
        String email,
        String phone) {

    public static PatientLookupResponse from(Patient patient) {
        User user = patient.getUser();
        return new PatientLookupResponse(patient.getId(), user.getFullName(), user.getEmail(), user.getPhone());
    }
}
