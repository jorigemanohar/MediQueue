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

import com.mediqueue.mediqueue.dto.CheckInResponse;
import com.mediqueue.mediqueue.dto.QrCheckInRequest;
import com.mediqueue.mediqueue.dto.TokenDetailResponse;
import com.mediqueue.mediqueue.dto.TokenResponse;
import com.mediqueue.mediqueue.dto.WalkInTokenRequest;
import com.mediqueue.mediqueue.entity.TokenSource;
import com.mediqueue.mediqueue.entity.TokenStatus;
import com.mediqueue.mediqueue.security.ClientIpResolver;
import com.mediqueue.mediqueue.service.CheckInService;
import com.mediqueue.mediqueue.service.TokenService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/reception")
@PreAuthorize("hasRole('RECEPTIONIST')")
public class ReceptionTokenController {

    private final TokenService tokenService;
    private final CheckInService checkInService;

    public ReceptionTokenController(TokenService tokenService, CheckInService checkInService) {
        this.tokenService = tokenService;
        this.checkInService = checkInService;
    }

    @GetMapping("/tokens")
    public Page<TokenResponse> listTokens(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long doctorId,
            @RequestParam(required = false) TokenStatus status,
            @RequestParam(required = false) TokenSource source,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return tokenService.listForReception(date, doctorId, status, source, query, page, size);
    }

    @GetMapping("/tokens/{id}")
    public TokenDetailResponse getToken(@PathVariable Long id) {
        return tokenService.getForReception(id);
    }

    @PostMapping("/tokens/walk-in")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenDetailResponse issueWalkIn(@Valid @RequestBody WalkInTokenRequest request,
                                           Authentication authentication,
                                           HttpServletRequest httpRequest) {
        return tokenService.issueWalkIn(authentication.getName(), request,
                ClientIpResolver.resolve(httpRequest));
    }

    @PostMapping("/check-ins/qr")
    public CheckInResponse checkInByQr(@Valid @RequestBody QrCheckInRequest request,
                                       Authentication authentication,
                                       HttpServletRequest httpRequest) {
        return checkInService.checkInByReceptionQr(authentication.getName(), request,
                ClientIpResolver.resolve(httpRequest));
    }

    @PatchMapping("/tokens/{id}/check-in")
    public CheckInResponse checkInManually(@PathVariable Long id,
                                           Authentication authentication,
                                           HttpServletRequest httpRequest) {
        return checkInService.checkInManuallyByReception(authentication.getName(), id,
                ClientIpResolver.resolve(httpRequest));
    }
}
