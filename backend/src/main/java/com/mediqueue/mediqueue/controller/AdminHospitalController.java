package com.mediqueue.mediqueue.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mediqueue.mediqueue.dto.BranchRequest;
import com.mediqueue.mediqueue.dto.BranchResponse;
import com.mediqueue.mediqueue.dto.HospitalRequest;
import com.mediqueue.mediqueue.dto.HospitalResponse;
import com.mediqueue.mediqueue.dto.UpdateUserStatusRequest;
import com.mediqueue.mediqueue.security.ClientIpResolver;
import com.mediqueue.mediqueue.service.HospitalService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminHospitalController {

    private final HospitalService hospitalService;

    public AdminHospitalController(HospitalService hospitalService) {
        this.hospitalService = hospitalService;
    }

    @GetMapping("/hospitals")
    public List<HospitalResponse> listHospitals() {
        return hospitalService.listHospitals();
    }

    @PostMapping("/hospitals")
    @ResponseStatus(HttpStatus.CREATED)
    public HospitalResponse createHospital(@Valid @RequestBody HospitalRequest request,
                                           Authentication authentication,
                                           HttpServletRequest httpRequest) {
        return hospitalService.createHospital(request, authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }

    @PutMapping("/hospitals/{id}")
    public HospitalResponse updateHospital(@PathVariable Long id,
                                           @Valid @RequestBody HospitalRequest request,
                                           Authentication authentication,
                                           HttpServletRequest httpRequest) {
        return hospitalService.updateHospital(id, request, authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }

    @PatchMapping("/hospitals/{id}/enabled")
    public HospitalResponse setHospitalEnabled(@PathVariable Long id,
                                               @Valid @RequestBody UpdateUserStatusRequest request,
                                               Authentication authentication,
                                               HttpServletRequest httpRequest) {
        return hospitalService.setHospitalEnabled(id, request.enabled(), authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }

    @GetMapping("/branches")
    public List<BranchResponse> listAllBranches() {
        return hospitalService.listAllBranches();
    }

    @GetMapping("/hospitals/{hospitalId}/branches")
    public List<BranchResponse> listBranches(@PathVariable Long hospitalId) {
        return hospitalService.listBranches(hospitalId);
    }

    @PostMapping("/hospitals/{hospitalId}/branches")
    @ResponseStatus(HttpStatus.CREATED)
    public BranchResponse createBranch(@PathVariable Long hospitalId,
                                       @Valid @RequestBody BranchRequest request,
                                       Authentication authentication,
                                       HttpServletRequest httpRequest) {
        return hospitalService.createBranch(hospitalId, request, authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }

    @PutMapping("/branches/{id}")
    public BranchResponse updateBranch(@PathVariable Long id,
                                       @Valid @RequestBody BranchRequest request,
                                       Authentication authentication,
                                       HttpServletRequest httpRequest) {
        return hospitalService.updateBranch(id, request, authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }

    @PatchMapping("/branches/{id}/enabled")
    public BranchResponse setBranchEnabled(@PathVariable Long id,
                                           @Valid @RequestBody UpdateUserStatusRequest request,
                                           Authentication authentication,
                                           HttpServletRequest httpRequest) {
        return hospitalService.setBranchEnabled(id, request.enabled(), authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }
}
