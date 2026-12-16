package com.mediqueue.mediqueue.controller;

import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mediqueue.mediqueue.dto.PatientQueueView;
import com.mediqueue.mediqueue.dto.TokenDetailResponse;
import com.mediqueue.mediqueue.dto.TokenResponse;
import com.mediqueue.mediqueue.service.QueueService;
import com.mediqueue.mediqueue.service.TokenService;

@RestController
@RequestMapping("/api/patients/me/tokens")
@PreAuthorize("hasRole('PATIENT')")
public class PatientTokenController {

    private final TokenService tokenService;
    private final QueueService queueService;

    public PatientTokenController(TokenService tokenService, QueueService queueService) {
        this.tokenService = tokenService;
        this.queueService = queueService;
    }

    @GetMapping
    public Page<TokenResponse> listTokens(@RequestParam(defaultValue = "all") String scope,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "10") int size,
                                          Authentication authentication) {
        return tokenService.listForPatient(authentication.getName(), scope, page, size);
    }

    @GetMapping("/{id}")
    public TokenDetailResponse getToken(@PathVariable Long id, Authentication authentication) {
        return tokenService.getForPatient(authentication.getName(), id);
    }

    @GetMapping("/{id}/queue")
    public PatientQueueView getTokenQueue(@PathVariable Long id, Authentication authentication) {
        return queueService.getPatientQueue(authentication.getName(), id);
    }
}
