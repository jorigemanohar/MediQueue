package com.mediqueue.mediqueue.controller;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mediqueue.mediqueue.dto.ChangePasswordRequest;
import com.mediqueue.mediqueue.dto.MessageResponse;
import com.mediqueue.mediqueue.dto.PatientProfileResponse;
import com.mediqueue.mediqueue.dto.ProfileUpdateRequest;
import com.mediqueue.mediqueue.security.ClientIpResolver;
import com.mediqueue.mediqueue.service.PatientService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/patients/me")
public class PatientController {

    private final PatientService patientService;

    public PatientController(PatientService patientService) {
        this.patientService = patientService;
    }

    @GetMapping
    public PatientProfileResponse getProfile(Authentication authentication) {
        return patientService.getProfile(authentication.getName());
    }

    @PutMapping
    public PatientProfileResponse updateProfile(@Valid @RequestBody ProfileUpdateRequest request,
                                                Authentication authentication,
                                                HttpServletRequest httpRequest) {
        return patientService.updateProfile(authentication.getName(), request, ClientIpResolver.resolve(httpRequest));
    }

    @PutMapping("/password")
    public MessageResponse changePassword(@Valid @RequestBody ChangePasswordRequest request,
                                          Authentication authentication,
                                          HttpServletRequest httpRequest) {
        patientService.changePassword(authentication.getName(), request, ClientIpResolver.resolve(httpRequest));
        return new MessageResponse("Password updated successfully.");
    }
}
