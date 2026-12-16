package com.mediqueue.mediqueue.service;

import java.util.List;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mediqueue.mediqueue.dto.DepartmentRequest;
import com.mediqueue.mediqueue.dto.DepartmentResponse;
import com.mediqueue.mediqueue.entity.Branch;
import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.DuplicateResourceException;
import com.mediqueue.mediqueue.exception.ResourceNotFoundException;
import com.mediqueue.mediqueue.repository.BranchRepository;
import com.mediqueue.mediqueue.repository.DepartmentRepository;
import com.mediqueue.mediqueue.repository.DoctorRepository;
import com.mediqueue.mediqueue.repository.UserRepository;

@Service
public class DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final BranchRepository branchRepository;
    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public DepartmentService(DepartmentRepository departmentRepository,
                             BranchRepository branchRepository,
                             DoctorRepository doctorRepository,
                             UserRepository userRepository,
                             AuditService auditService) {
        this.departmentRepository = departmentRepository;
        this.branchRepository = branchRepository;
        this.doctorRepository = doctorRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponse> listDepartments(Long branchId) {
        requireBranch(branchId);
        return departmentRepository.findByBranchIdOrderByNameAsc(branchId).stream()
                .map(department -> DepartmentResponse.from(department,
                        doctorRepository.countByDepartmentId(department.getId())))
                .toList();
    }

    @Transactional
    public DepartmentResponse createDepartment(Long branchId, DepartmentRequest request,
                                               String actorEmail, String ipAddress) {
        Branch branch = requireBranch(branchId);
        String code = HospitalService.normalizeCode(request.code());
        if (departmentRepository.existsByBranchIdAndCodeIgnoreCase(branchId, code)) {
            throw new DuplicateResourceException("A department with this code already exists in this branch.");
        }
        User actor = requireActor(actorEmail);

        Department department = new Department();
        department.setBranch(branch);
        apply(department, request, code);
        department.setEnabled(true);
        try {
            department = departmentRepository.saveAndFlush(department);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("A department with this code already exists in this branch.");
        }

        auditService.record(actor, "DEPARTMENT_CREATED", "DEPARTMENT", String.valueOf(department.getId()),
                Map.of("branchId", branchId, "name", department.getName(), "code", department.getCode()), ipAddress);
        return DepartmentResponse.from(department, 0);
    }

    @Transactional
    public DepartmentResponse updateDepartment(Long id, DepartmentRequest request,
                                               String actorEmail, String ipAddress) {
        Department department = requireDepartment(id);
        Long branchId = department.getBranch().getId();
        String code = HospitalService.normalizeCode(request.code());
        if (!department.getCode().equalsIgnoreCase(code)
                && departmentRepository.existsByBranchIdAndCodeIgnoreCase(branchId, code)) {
            throw new DuplicateResourceException("A department with this code already exists in this branch.");
        }
        User actor = requireActor(actorEmail);

        apply(department, request, code);
        try {
            department = departmentRepository.saveAndFlush(department);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("A department with this code already exists in this branch.");
        }

        auditService.record(actor, "DEPARTMENT_UPDATED", "DEPARTMENT", String.valueOf(department.getId()),
                Map.of("branchId", branchId, "name", department.getName(), "code", department.getCode()), ipAddress);
        return DepartmentResponse.from(department, doctorRepository.countByDepartmentId(department.getId()));
    }

    @Transactional
    public DepartmentResponse setDepartmentEnabled(Long id, boolean enabled, String actorEmail, String ipAddress) {
        Department department = requireDepartment(id);
        User actor = requireActor(actorEmail);

        department.setEnabled(enabled);
        department = departmentRepository.save(department);

        auditService.record(actor, "DEPARTMENT_STATUS_CHANGED", "DEPARTMENT", String.valueOf(department.getId()),
                Map.of("enabled", enabled), ipAddress);
        return DepartmentResponse.from(department, doctorRepository.countByDepartmentId(department.getId()));
    }

    private Branch requireBranch(Long id) {
        return branchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Branch not found."));
    }

    private Department requireDepartment(Long id) {
        return departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found."));
    }

    private User requireActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
    }

    private void apply(Department department, DepartmentRequest request, String code) {
        department.setName(request.name().trim());
        department.setCode(code);
        String description = request.description() == null ? null : request.description().trim();
        department.setDescription(description == null || description.isEmpty() ? null : description);
    }
}
