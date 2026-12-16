package com.mediqueue.mediqueue.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mediqueue.mediqueue.dto.ServiceQueueOptionResponse;
import com.mediqueue.mediqueue.dto.ServiceQueueSnapshot;
import com.mediqueue.mediqueue.service.ServiceQueueService;

/**
 * Public endpoints for the laboratory/pharmacy display screens. Anonymous by design and
 * privacy-safe: responses carry token numbers only, never patient identity details.
 */
@RestController
@RequestMapping("/api/kiosk/service-queue")
public class KioskServiceQueueController {

    private final ServiceQueueService serviceQueueService;

    public KioskServiceQueueController(ServiceQueueService serviceQueueService) {
        this.serviceQueueService = serviceQueueService;
    }

    @GetMapping("/queues")
    public List<ServiceQueueOptionResponse> listQueues() {
        return serviceQueueService.listKioskQueues();
    }

    @GetMapping("/{queueId}")
    public ServiceQueueSnapshot getQueue(
            @PathVariable Long queueId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return serviceQueueService.getKioskSnapshot(queueId, date);
    }
}
