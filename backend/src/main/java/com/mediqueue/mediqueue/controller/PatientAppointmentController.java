package com.mediqueue.mediqueue.controller;

import org.springframework.data.domain.Page;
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

import com.mediqueue.mediqueue.dto.AppointmentBookRequest;
import com.mediqueue.mediqueue.dto.AppointmentResponse;
import com.mediqueue.mediqueue.dto.CancelAppointmentRequest;
import com.mediqueue.mediqueue.dto.RescheduleRequest;
import com.mediqueue.mediqueue.security.ClientIpResolver;
import com.mediqueue.mediqueue.service.AppointmentService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/patients/me/appointments")
@PreAuthorize("hasRole('PATIENT')")
public class PatientAppointmentController {

    private final AppointmentService appointmentService;

    public PatientAppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @GetMapping
    public Page<AppointmentResponse> listAppointments(@RequestParam(defaultValue = "all") String scope,
                                                      @RequestParam(defaultValue = "0") int page,
                                                      @RequestParam(defaultValue = "10") int size,
                                                      Authentication authentication) {
        return appointmentService.listForPatient(authentication.getName(), scope, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse bookAppointment(@Valid @RequestBody AppointmentBookRequest request,
                                               Authentication authentication,
                                               HttpServletRequest httpRequest) {
        return appointmentService.bookForPatient(authentication.getName(), request,
                ClientIpResolver.resolve(httpRequest));
    }

    @PatchMapping("/{id}/cancel")
    public AppointmentResponse cancelAppointment(@PathVariable Long id,
                                                 @Valid @RequestBody(required = false) CancelAppointmentRequest request,
                                                 Authentication authentication,
                                                 HttpServletRequest httpRequest) {
        return appointmentService.cancelForPatient(authentication.getName(), id, request,
                ClientIpResolver.resolve(httpRequest));
    }

    @PatchMapping("/{id}/reschedule")
    public AppointmentResponse rescheduleAppointment(@PathVariable Long id,
                                                     @Valid @RequestBody RescheduleRequest request,
                                                     Authentication authentication,
                                                     HttpServletRequest httpRequest) {
        return appointmentService.rescheduleForPatient(authentication.getName(), id, request,
                ClientIpResolver.resolve(httpRequest));
    }
}
