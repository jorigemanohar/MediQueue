package com.mediqueue.mediqueue.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mediqueue.mediqueue.dto.BranchResponse;
import com.mediqueue.mediqueue.dto.CatalogDoctorDetailResponse;
import com.mediqueue.mediqueue.dto.CatalogDoctorResponse;
import com.mediqueue.mediqueue.dto.DepartmentResponse;
import com.mediqueue.mediqueue.dto.DoctorSlotsResponse;
import com.mediqueue.mediqueue.dto.HospitalResponse;
import com.mediqueue.mediqueue.service.AppointmentService;
import com.mediqueue.mediqueue.service.CatalogService;

@RestController
@RequestMapping("/api/catalog")
public class CatalogController {

    private final CatalogService catalogService;
    private final AppointmentService appointmentService;

    public CatalogController(CatalogService catalogService, AppointmentService appointmentService) {
        this.catalogService = catalogService;
        this.appointmentService = appointmentService;
    }

    @GetMapping("/hospitals")
    public List<HospitalResponse> listHospitals() {
        return catalogService.listHospitals();
    }

    @GetMapping("/hospitals/{hospitalId}/branches")
    public List<BranchResponse> listBranches(@PathVariable Long hospitalId) {
        return catalogService.listBranches(hospitalId);
    }

    @GetMapping("/branches/{branchId}/departments")
    public List<DepartmentResponse> listDepartments(@PathVariable Long branchId) {
        return catalogService.listDepartments(branchId);
    }

    @GetMapping("/departments/{departmentId}/doctors")
    public List<CatalogDoctorResponse> listDoctors(@PathVariable Long departmentId) {
        return catalogService.listDoctors(departmentId);
    }

    @GetMapping("/doctors/{doctorId}")
    public CatalogDoctorDetailResponse getDoctor(@PathVariable Long doctorId) {
        return catalogService.getDoctor(doctorId);
    }

    @GetMapping("/doctors/{doctorId}/slots")
    public DoctorSlotsResponse getDoctorSlots(
            @PathVariable Long doctorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return appointmentService.getDoctorSlots(doctorId, date);
    }
}
