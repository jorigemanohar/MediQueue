package com.mediqueue.mediqueue.controller;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mediqueue.mediqueue.dto.PatientServiceTokenView;
import com.mediqueue.mediqueue.service.ServiceQueueService;

@RestController
@RequestMapping("/api/patients/me/service-tokens")
@PreAuthorize("hasRole('PATIENT')")
public class PatientServiceTokenController {

    private final ServiceQueueService serviceQueueService;

    public PatientServiceTokenController(ServiceQueueService serviceQueueService) {
        this.serviceQueueService = serviceQueueService;
    }

    @GetMapping
    public List<PatientServiceTokenView> listMyServiceTokens(Authentication authentication) {
        return serviceQueueService.listPatientServiceTokens(authentication.getName());
    }
}
