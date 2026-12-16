package com.mediqueue.mediqueue.service;

import java.util.Map;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mediqueue.mediqueue.dto.ChangePasswordRequest;
import com.mediqueue.mediqueue.dto.PatientProfileResponse;
import com.mediqueue.mediqueue.dto.ProfileUpdateRequest;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.BadRequestException;
import com.mediqueue.mediqueue.exception.ResourceNotFoundException;
import com.mediqueue.mediqueue.repository.PatientRepository;
import com.mediqueue.mediqueue.repository.UserRepository;

@Service
public class PatientService {

    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public PatientService(UserRepository userRepository,
                          PatientRepository patientRepository,
                          PasswordEncoder passwordEncoder,
                          AuditService auditService) {
        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PatientProfileResponse getProfile(String email) {
        User user = requireUser(email);
        return PatientProfileResponse.from(requirePatient(user.getId()));
    }

    @Transactional
    public PatientProfileResponse updateProfile(String email, ProfileUpdateRequest request, String ipAddress) {
        User user = requireUser(email);
        Patient patient = requirePatient(user.getId());

        user.setFullName(request.fullName().trim());
        user.setPhone(trimToNull(request.phone()));
        userRepository.save(user);

        patient.setDateOfBirth(request.dateOfBirth());
        patient.setGender(request.gender());
        patient.setBloodGroup(trimToNull(request.bloodGroup()));
        patient.setAddress(trimToNull(request.address()));
        patient.setEmergencyContactName(trimToNull(request.emergencyContactName()));
        patient.setEmergencyContactPhone(trimToNull(request.emergencyContactPhone()));
        patient = patientRepository.save(patient);

        auditService.record(user, "PROFILE_UPDATED", "PATIENT", String.valueOf(patient.getId()),
                Map.of(), ipAddress);

        return PatientProfileResponse.from(patient);
    }

    @Transactional
    public void changePassword(String email, ChangePasswordRequest request, String ipAddress) {
        User user = requireUser(email);

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect.");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BadRequestException("New password must be different from the current password.");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);

        auditService.record(user, "PASSWORD_CHANGED", "USER", String.valueOf(user.getId()),
                Map.of(), ipAddress);
    }

    private User requireUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
    }

    private Patient requirePatient(Long userId) {
        return patientRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found."));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
