package com.mediqueue.mediqueue.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mediqueue.mediqueue.dto.BranchResponse;
import com.mediqueue.mediqueue.dto.CatalogDoctorDetailResponse;
import com.mediqueue.mediqueue.dto.CatalogDoctorResponse;
import com.mediqueue.mediqueue.dto.DepartmentResponse;
import com.mediqueue.mediqueue.dto.HospitalResponse;
import com.mediqueue.mediqueue.dto.ScheduleResponse;
import com.mediqueue.mediqueue.entity.Branch;
import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.Hospital;
import com.mediqueue.mediqueue.exception.ResourceNotFoundException;
import com.mediqueue.mediqueue.repository.BranchRepository;
import com.mediqueue.mediqueue.repository.DepartmentRepository;
import com.mediqueue.mediqueue.repository.DoctorRepository;
import com.mediqueue.mediqueue.repository.DoctorScheduleRepository;
import com.mediqueue.mediqueue.repository.HospitalRepository;

@Service
public class CatalogService {

    private final HospitalRepository hospitalRepository;
    private final BranchRepository branchRepository;
    private final DepartmentRepository departmentRepository;
    private final DoctorRepository doctorRepository;
    private final DoctorScheduleRepository scheduleRepository;

    public CatalogService(HospitalRepository hospitalRepository,
                          BranchRepository branchRepository,
                          DepartmentRepository departmentRepository,
                          DoctorRepository doctorRepository,
                          DoctorScheduleRepository scheduleRepository) {
        this.hospitalRepository = hospitalRepository;
        this.branchRepository = branchRepository;
        this.departmentRepository = departmentRepository;
        this.doctorRepository = doctorRepository;
        this.scheduleRepository = scheduleRepository;
    }

    @Transactional(readOnly = true)
    public List<HospitalResponse> listHospitals() {
        return hospitalRepository.findByEnabledTrueOrderByNameAsc().stream()
                .map(hospital -> HospitalResponse.from(hospital, branchRepository.countByHospitalId(hospital.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BranchResponse> listBranches(Long hospitalId) {
        Hospital hospital = hospitalRepository.findById(hospitalId)
                .filter(Hospital::isEnabled)
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found."));
        return branchRepository.findByHospitalIdAndEnabledTrueOrderByNameAsc(hospital.getId()).stream()
                .map(branch -> BranchResponse.from(branch, departmentRepository.countByBranchId(branch.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponse> listDepartments(Long branchId) {
        Branch branch = branchRepository.findById(branchId)
                .filter(b -> b.isEnabled() && b.getHospital().isEnabled())
                .orElseThrow(() -> new ResourceNotFoundException("Branch not found."));
        return departmentRepository.findByBranchIdAndEnabledTrueOrderByNameAsc(branch.getId()).stream()
                .map(department -> DepartmentResponse.from(department,
                        doctorRepository.countByDepartmentId(department.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CatalogDoctorResponse> listDoctors(Long departmentId) {
        Department department = departmentRepository.findById(departmentId)
                .filter(this::isVisible)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found."));
        return doctorRepository.findByDepartmentIdAndEnabledTrueOrderByUserFullNameAsc(department.getId()).stream()
                .map(CatalogDoctorResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public CatalogDoctorDetailResponse getDoctor(Long doctorId) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .filter(Doctor::isEnabled)
                .filter(d -> isVisible(d.getDepartment()))
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found."));
        List<ScheduleResponse> schedules = scheduleRepository
                .findByDoctorIdAndEnabledTrueOrderByDayOfWeekAscStartTimeAsc(doctor.getId()).stream()
                .map(ScheduleResponse::from)
                .toList();
        return new CatalogDoctorDetailResponse(CatalogDoctorResponse.from(doctor), schedules);
    }

    private boolean isVisible(Department department) {
        return department.isEnabled() && department.getBranch().isEnabled()
                && department.getBranch().getHospital().isEnabled();
    }
}
