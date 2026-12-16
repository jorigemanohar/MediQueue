package com.mediqueue.mediqueue.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mediqueue.mediqueue.dto.DoctorQueueView;
import com.mediqueue.mediqueue.dto.ReceptionQueueBoardResponse;
import com.mediqueue.mediqueue.dto.SkipQueueTokenRequest;
import com.mediqueue.mediqueue.security.ClientIpResolver;
import com.mediqueue.mediqueue.service.QueueService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/reception/queue")
@PreAuthorize("hasRole('RECEPTIONIST')")
public class ReceptionQueueController {

    private final QueueService queueService;

    public ReceptionQueueController(QueueService queueService) {
        this.queueService = queueService;
    }

    @GetMapping
    public ReceptionQueueBoardResponse getBoard(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long doctorId) {
        return queueService.getReceptionBoard(date, doctorId);
    }

    @PostMapping("/{doctorId}/call-next")
    public DoctorQueueView callNext(@PathVariable Long doctorId,
                                    Authentication authentication,
                                    HttpServletRequest httpRequest) {
        return queueService.callNextForReception(authentication.getName(), doctorId,
                ClientIpResolver.resolve(httpRequest));
    }

    @PostMapping("/{doctorId}/recall")
    public DoctorQueueView recall(@PathVariable Long doctorId,
                                  Authentication authentication,
                                  HttpServletRequest httpRequest) {
        return queueService.recallForReception(authentication.getName(), doctorId,
                ClientIpResolver.resolve(httpRequest));
    }

    @PostMapping("/{doctorId}/skip")
    public DoctorQueueView skip(@PathVariable Long doctorId,
                                @Valid @RequestBody(required = false) SkipQueueTokenRequest request,
                                Authentication authentication,
                                HttpServletRequest httpRequest) {
        return queueService.skipForReception(authentication.getName(), doctorId,
                request == null ? null : request.reason(), ClientIpResolver.resolve(httpRequest));
    }
}
