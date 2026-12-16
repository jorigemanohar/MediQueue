package com.mediqueue.mediqueue.controller;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mediqueue.mediqueue.dto.DoctorCreateRequest;
import com.mediqueue.mediqueue.dto.DoctorResponse;
import com.mediqueue.mediqueue.dto.DoctorUpdateRequest;
import com.mediqueue.mediqueue.dto.ScheduleRequest;
import com.mediqueue.mediqueue.dto.ScheduleResponse;
import com.mediqueue.mediqueue.dto.UpdateUserStatusRequest;
import com.mediqueue.mediqueue.security.ClientIpResolver;
import com.mediqueue.mediqueue.service.DoctorService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminDoctorController {

    private final DoctorService doctorService;

    public AdminDoctorController(DoctorService doctorService) {
        this.doctorService = doctorService;
    }

    @GetMapping("/doctors")
    public Page<DoctorResponse> listDoctors(@RequestParam(required = false) Long departmentId,
                                            @RequestParam(required = false) String query,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        return doctorService.listDoctors(departmentId, query, pageable);
    }

    @GetMapping("/doctors/{id}")
    public DoctorResponse getDoctor(@PathVariable Long id) {
        return doctorService.getDoctor(id);
    }

    @PostMapping("/doctors")
    @ResponseStatus(HttpStatus.CREATED)
    public DoctorResponse createDoctor(@Valid @RequestBody DoctorCreateRequest request,
                                       Authentication authentication,
                                       HttpServletRequest httpRequest) {
        return doctorService.createDoctor(request, authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }

    @PutMapping("/doctors/{id}")
    public DoctorResponse updateDoctor(@PathVariable Long id,
                                       @Valid @RequestBody DoctorUpdateRequest request,
                                       Authentication authentication,
                                       HttpServletRequest httpRequest) {
        return doctorService.updateDoctor(id, request, authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }

    @PatchMapping("/doctors/{id}/enabled")
    public DoctorResponse setDoctorEnabled(@PathVariable Long id,
                                           @Valid @RequestBody UpdateUserStatusRequest request,
                                           Authentication authentication,
                                           HttpServletRequest httpRequest) {
        return doctorService.setDoctorEnabled(id, request.enabled(), authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }

    @DeleteMapping("/doctors/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDoctor(@PathVariable Long id,
                             Authentication authentication,
                             HttpServletRequest httpRequest) {
        doctorService.deleteDoctor(id, authentication.getName(), ClientIpResolver.resolve(httpRequest));
    }

    @GetMapping("/doctors/{doctorId}/schedules")
    public List<ScheduleResponse> listSchedules(@PathVariable Long doctorId) {
        return doctorService.listSchedules(doctorId);
    }

    @PostMapping("/doctors/{doctorId}/schedules")
    @ResponseStatus(HttpStatus.CREATED)
    public ScheduleResponse createSchedule(@PathVariable Long doctorId,
                                           @Valid @RequestBody ScheduleRequest request,
                                           Authentication authentication,
                                           HttpServletRequest httpRequest) {
        return doctorService.createSchedule(doctorId, request, authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }

    @PutMapping("/schedules/{id}")
    public ScheduleResponse updateSchedule(@PathVariable Long id,
                                           @Valid @RequestBody ScheduleRequest request,
                                           Authentication authentication,
                                           HttpServletRequest httpRequest) {
        return doctorService.updateSchedule(id, request, authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }

    @DeleteMapping("/schedules/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSchedule(@PathVariable Long id,
                               Authentication authentication,
                               HttpServletRequest httpRequest) {
        doctorService.deleteSchedule(id, authentication.getName(), ClientIpResolver.resolve(httpRequest));
    }
}
