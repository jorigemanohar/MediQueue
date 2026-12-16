package com.mediqueue.mediqueue.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mediqueue.mediqueue.dto.KioskCheckInResponse;
import com.mediqueue.mediqueue.dto.KioskQueueDoctorResponse;
import com.mediqueue.mediqueue.dto.QrCheckInRequest;
import com.mediqueue.mediqueue.dto.QueueSnapshot;
import com.mediqueue.mediqueue.security.ClientIpResolver;
import com.mediqueue.mediqueue.service.CheckInService;
import com.mediqueue.mediqueue.service.QueueService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/**
 * Public self-service kiosk endpoints. Kept anonymous so a shared kiosk device never needs a
 * staff session; every response deliberately omits patient identity details.
 */
@RestController
@RequestMapping("/api/kiosk")
public class KioskController {

    private final CheckInService checkInService;
    private final QueueService queueService;

    public KioskController(CheckInService checkInService, QueueService queueService) {
        this.checkInService = checkInService;
        this.queueService = queueService;
    }

    @PostMapping("/check-in")
    public KioskCheckInResponse checkIn(@Valid @RequestBody QrCheckInRequest request,
                                        HttpServletRequest httpRequest) {
        return checkInService.kioskCheckIn(request, ClientIpResolver.resolve(httpRequest));
    }

    @GetMapping("/queue/doctors")
    public List<KioskQueueDoctorResponse> listQueueDoctors() {
        return queueService.listKioskDoctors();
    }

    @GetMapping("/queue/{doctorId}")
    public QueueSnapshot getQueue(@PathVariable Long doctorId,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                  LocalDate date) {
        return queueService.getKioskQueue(doctorId, date);
    }
}
