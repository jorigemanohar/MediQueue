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

import com.mediqueue.mediqueue.dto.CancelServiceTokenRequest;
import com.mediqueue.mediqueue.dto.ServiceQueueBoardResponse;
import com.mediqueue.mediqueue.dto.ServiceQueueView;
import com.mediqueue.mediqueue.dto.SkipQueueTokenRequest;
import com.mediqueue.mediqueue.entity.ServiceType;
import com.mediqueue.mediqueue.security.ClientIpResolver;
import com.mediqueue.mediqueue.service.ServiceQueueService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/**
 * Live console for laboratory ({@code /api/lab/queue}) and pharmacy ({@code /api/pharmacy/queue})
 * counters. URL security rules restrict each scope to its own staff role.
 */
@RestController
@RequestMapping("/api/{scope:lab|pharmacy}/queue")
@PreAuthorize("hasAnyRole('LAB_STAFF','PHARMACY_STAFF')")
public class ServiceQueueController {

    private final ServiceQueueService serviceQueueService;

    public ServiceQueueController(ServiceQueueService serviceQueueService) {
        this.serviceQueueService = serviceQueueService;
    }

    @GetMapping
    public ServiceQueueBoardResponse getBoard(
            @PathVariable String scope,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return serviceQueueService.getStaffBoard(serviceType(scope), date);
    }

    @GetMapping("/{queueId}")
    public ServiceQueueView getQueue(
            @PathVariable String scope,
            @PathVariable Long queueId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return serviceQueueService.getStaffQueueView(serviceType(scope), queueId, date);
    }

    @PostMapping("/{queueId}/call-next")
    public ServiceQueueView callNext(@PathVariable String scope,
                                     @PathVariable Long queueId,
                                     Authentication authentication,
                                     HttpServletRequest httpRequest) {
        return serviceQueueService.callNext(serviceType(scope), queueId, authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }

    @PostMapping("/{queueId}/recall")
    public ServiceQueueView recall(@PathVariable String scope,
                                   @PathVariable Long queueId,
                                   Authentication authentication,
                                   HttpServletRequest httpRequest) {
        return serviceQueueService.recall(serviceType(scope), queueId, authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }

    @PostMapping("/{queueId}/skip")
    public ServiceQueueView skip(@PathVariable String scope,
                                 @PathVariable Long queueId,
                                 @Valid @RequestBody(required = false) SkipQueueTokenRequest request,
                                 Authentication authentication,
                                 HttpServletRequest httpRequest) {
        return serviceQueueService.skip(serviceType(scope), queueId, request == null ? null : request.reason(),
                authentication.getName(), ClientIpResolver.resolve(httpRequest));
    }

    @PostMapping("/{queueId}/start-service")
    public ServiceQueueView startService(@PathVariable String scope,
                                         @PathVariable Long queueId,
                                         Authentication authentication,
                                         HttpServletRequest httpRequest) {
        return serviceQueueService.startService(serviceType(scope), queueId, authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }

    @PostMapping("/{queueId}/complete-service")
    public ServiceQueueView completeService(@PathVariable String scope,
                                            @PathVariable Long queueId,
                                            Authentication authentication,
                                            HttpServletRequest httpRequest) {
        return serviceQueueService.completeService(serviceType(scope), queueId, authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }

    @PostMapping("/{queueId}/tokens/{tokenId}/cancel")
    public ServiceQueueView cancelToken(@PathVariable String scope,
                                        @PathVariable Long queueId,
                                        @PathVariable Long tokenId,
                                        @Valid @RequestBody(required = false) CancelServiceTokenRequest request,
                                        Authentication authentication,
                                        HttpServletRequest httpRequest) {
        return serviceQueueService.cancelToken(serviceType(scope), queueId, tokenId,
                request == null ? null : request.reason(),
                authentication.getName(), ClientIpResolver.resolve(httpRequest));
    }

    private ServiceType serviceType(String scope) {
        return "pharmacy".equalsIgnoreCase(scope) ? ServiceType.PHARMACY : ServiceType.LABORATORY;
    }
}
