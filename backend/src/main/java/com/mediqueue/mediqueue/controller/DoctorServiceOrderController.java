package com.mediqueue.mediqueue.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mediqueue.mediqueue.dto.ServiceOrderContextResponse;
import com.mediqueue.mediqueue.dto.ServiceOrderRequest;
import com.mediqueue.mediqueue.dto.ServiceTokenEntryView;
import com.mediqueue.mediqueue.security.ClientIpResolver;
import com.mediqueue.mediqueue.service.ServiceQueueService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/doctor/service-orders")
@PreAuthorize("hasRole('DOCTOR')")
public class DoctorServiceOrderController {

    private final ServiceQueueService serviceQueueService;

    public DoctorServiceOrderController(ServiceQueueService serviceQueueService) {
        this.serviceQueueService = serviceQueueService;
    }

    @GetMapping("/context")
    public ServiceOrderContextResponse getContext(Authentication authentication) {
        return serviceQueueService.getDoctorContext(authentication.getName());
    }

    @GetMapping
    public List<ServiceTokenEntryView> listOrders(Authentication authentication) {
        return serviceQueueService.listDoctorOrders(authentication.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ServiceTokenEntryView createOrder(@Valid @RequestBody ServiceOrderRequest request,
                                             Authentication authentication,
                                             HttpServletRequest httpRequest) {
        return serviceQueueService.createServiceOrder(authentication.getName(), request,
                ClientIpResolver.resolve(httpRequest));
    }
}
