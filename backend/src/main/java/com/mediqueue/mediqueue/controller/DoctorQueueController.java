package com.mediqueue.mediqueue.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mediqueue.mediqueue.dto.DoctorQueueView;
import com.mediqueue.mediqueue.dto.SkipQueueTokenRequest;
import com.mediqueue.mediqueue.security.ClientIpResolver;
import com.mediqueue.mediqueue.service.QueueService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/doctor/queue")
@PreAuthorize("hasRole('DOCTOR')")
public class DoctorQueueController {

    private final QueueService queueService;

    public DoctorQueueController(QueueService queueService) {
        this.queueService = queueService;
    }

    @GetMapping
    public DoctorQueueView getQueue(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            Authentication authentication) {
        return queueService.getDoctorQueue(authentication.getName(), date);
    }

    @PostMapping("/call-next")
    public DoctorQueueView callNext(Authentication authentication, HttpServletRequest httpRequest) {
        return queueService.callNextForDoctor(authentication.getName(), ClientIpResolver.resolve(httpRequest));
    }

    @PostMapping("/recall")
    public DoctorQueueView recall(Authentication authentication, HttpServletRequest httpRequest) {
        return queueService.recallForDoctor(authentication.getName(), ClientIpResolver.resolve(httpRequest));
    }

    @PostMapping("/skip")
    public DoctorQueueView skip(@Valid @RequestBody(required = false) SkipQueueTokenRequest request,
                                Authentication authentication,
                                HttpServletRequest httpRequest) {
        return queueService.skipForDoctor(authentication.getName(), request == null ? null : request.reason(),
                ClientIpResolver.resolve(httpRequest));
    }

    @PostMapping("/start-consultation")
    public DoctorQueueView startConsultation(Authentication authentication, HttpServletRequest httpRequest) {
        return queueService.startConsultationForDoctor(authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }

    @PostMapping("/complete-consultation")
    public DoctorQueueView completeConsultation(Authentication authentication, HttpServletRequest httpRequest) {
        return queueService.completeConsultationForDoctor(authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }
}
