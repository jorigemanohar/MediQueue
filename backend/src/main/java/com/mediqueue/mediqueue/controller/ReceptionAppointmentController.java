package com.mediqueue.mediqueue.controller;

import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mediqueue.mediqueue.dto.AppointmentResponse;
import com.mediqueue.mediqueue.dto.AppointmentStatusUpdateRequest;
import com.mediqueue.mediqueue.dto.CancelAppointmentRequest;
import com.mediqueue.mediqueue.dto.PatientLookupResponse;
import com.mediqueue.mediqueue.dto.ReceptionAppointmentRequest;
import com.mediqueue.mediqueue.dto.RescheduleRequest;
import com.mediqueue.mediqueue.entity.AppointmentStatus;
import com.mediqueue.mediqueue.security.ClientIpResolver;
import com.mediqueue.mediqueue.service.AppointmentService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/reception")
@PreAuthorize("hasRole('RECEPTIONIST')")
public class ReceptionAppointmentController {

    private final AppointmentService appointmentService;

    public ReceptionAppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @GetMapping("/patients")
    public Page<PatientLookupResponse> lookupPatients(@RequestParam(required = false) String query,
                                                      @RequestParam(defaultValue = "0") int page,
                                                      @RequestParam(defaultValue = "10") int size) {
        return appointmentService.lookupPatients(query, page, size);
    }

    @GetMapping("/appointments")
    public Page<AppointmentResponse> listAppointments(
            @RequestParam(required = false) Long patientId,
            @RequestParam(required = false) Long doctorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "all") String scope,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return appointmentService.listForReception(patientId, doctorId, date, status, query, scope, page, size);
    }

    @PostMapping("/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse bookAppointment(@Valid @RequestBody ReceptionAppointmentRequest request,
                                               Authentication authentication,
                                               HttpServletRequest httpRequest) {
        return appointmentService.bookForPatientByReception(authentication.getName(), request,
                ClientIpResolver.resolve(httpRequest));
    }

    @PatchMapping("/appointments/{id}/cancel")
    public AppointmentResponse cancelAppointment(@PathVariable Long id,
                                                 @Valid @RequestBody(required = false) CancelAppointmentRequest request,
                                                 Authentication authentication,
                                                 HttpServletRequest httpRequest) {
        return appointmentService.cancelForReception(authentication.getName(), id, request,
                ClientIpResolver.resolve(httpRequest));
    }

    @PatchMapping("/appointments/{id}/reschedule")
    public AppointmentResponse rescheduleAppointment(@PathVariable Long id,
                                                     @Valid @RequestBody RescheduleRequest request,
                                                     Authentication authentication,
                                                     HttpServletRequest httpRequest) {
        return appointmentService.rescheduleForReception(authentication.getName(), id, request,
                ClientIpResolver.resolve(httpRequest));
    }

    @PatchMapping("/appointments/{id}/status")
    public AppointmentResponse updateStatus(@PathVariable Long id,
                                            @Valid @RequestBody AppointmentStatusUpdateRequest request,
                                            Authentication authentication,
                                            HttpServletRequest httpRequest) {
        return appointmentService.updateStatusByReception(authentication.getName(), id, request,
                ClientIpResolver.resolve(httpRequest));
    }
}
