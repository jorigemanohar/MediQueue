package com.mediqueue.mediqueue.service;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mediqueue.mediqueue.dto.BranchRequest;
import com.mediqueue.mediqueue.dto.BranchResponse;
import com.mediqueue.mediqueue.dto.HospitalRequest;
import com.mediqueue.mediqueue.dto.HospitalResponse;
import com.mediqueue.mediqueue.entity.Branch;
import com.mediqueue.mediqueue.entity.Hospital;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.DuplicateResourceException;
import com.mediqueue.mediqueue.exception.ResourceNotFoundException;
import com.mediqueue.mediqueue.repository.BranchRepository;
import com.mediqueue.mediqueue.repository.DepartmentRepository;
import com.mediqueue.mediqueue.repository.HospitalRepository;
import com.mediqueue.mediqueue.repository.UserRepository;

@Service
public class HospitalService {

    private final HospitalRepository hospitalRepository;
    private final BranchRepository branchRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public HospitalService(HospitalRepository hospitalRepository,
                           BranchRepository branchRepository,
                           DepartmentRepository departmentRepository,
                           UserRepository userRepository,
                           AuditService auditService) {
        this.hospitalRepository = hospitalRepository;
        this.branchRepository = branchRepository;
        this.departmentRepository = departmentRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<HospitalResponse> listHospitals() {
        return hospitalRepository.findAllByOrderByNameAsc().stream()
                .map(hospital -> HospitalResponse.from(hospital, branchRepository.countByHospitalId(hospital.getId())))
                .toList();
    }

    @Transactional
    public HospitalResponse createHospital(HospitalRequest request, String actorEmail, String ipAddress) {
        String code = normalizeCode(request.code());
        if (hospitalRepository.existsByCodeIgnoreCase(code)) {
            throw new DuplicateResourceException("A hospital with this code already exists.");
        }
        User actor = requireActor(actorEmail);

        Hospital hospital = new Hospital();
        apply(hospital, request, code);
        hospital.setEnabled(true);
        try {
            hospital = hospitalRepository.saveAndFlush(hospital);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("A hospital with this code already exists.");
        }

        auditService.record(actor, "HOSPITAL_CREATED", "HOSPITAL", String.valueOf(hospital.getId()),
                Map.of("name", hospital.getName(), "code", hospital.getCode()), ipAddress);
        return HospitalResponse.from(hospital, 0);
    }

    @Transactional
    public HospitalResponse updateHospital(Long id, HospitalRequest request, String actorEmail, String ipAddress) {
        Hospital hospital = requireHospital(id);
        String code = normalizeCode(request.code());
        if (!hospital.getCode().equalsIgnoreCase(code) && hospitalRepository.existsByCodeIgnoreCase(code)) {
            throw new DuplicateResourceException("A hospital with this code already exists.");
        }
        User actor = requireActor(actorEmail);

        apply(hospital, request, code);
        try {
            hospital = hospitalRepository.saveAndFlush(hospital);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("A hospital with this code already exists.");
        }

        auditService.record(actor, "HOSPITAL_UPDATED", "HOSPITAL", String.valueOf(hospital.getId()),
                Map.of("name", hospital.getName(), "code", hospital.getCode()), ipAddress);
        return HospitalResponse.from(hospital, branchRepository.countByHospitalId(hospital.getId()));
    }

    @Transactional
    public HospitalResponse setHospitalEnabled(Long id, boolean enabled, String actorEmail, String ipAddress) {
        Hospital hospital = requireHospital(id);
        User actor = requireActor(actorEmail);

        hospital.setEnabled(enabled);
        hospital = hospitalRepository.save(hospital);

        auditService.record(actor, "HOSPITAL_STATUS_CHANGED", "HOSPITAL", String.valueOf(hospital.getId()),
                Map.of("enabled", enabled), ipAddress);
        return HospitalResponse.from(hospital, branchRepository.countByHospitalId(hospital.getId()));
    }

    @Transactional(readOnly = true)
    public List<BranchResponse> listAllBranches() {
        return branchRepository.findAllByOrderByNameAsc().stream()
                .map(branch -> BranchResponse.from(branch, departmentRepository.countByBranchId(branch.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BranchResponse> listBranches(Long hospitalId) {
        requireHospital(hospitalId);
        return branchRepository.findByHospitalIdOrderByNameAsc(hospitalId).stream()
                .map(branch -> BranchResponse.from(branch, departmentRepository.countByBranchId(branch.getId())))
                .toList();
    }

    @Transactional
    public BranchResponse createBranch(Long hospitalId, BranchRequest request, String actorEmail, String ipAddress) {
        Hospital hospital = requireHospital(hospitalId);
        String code = normalizeCode(request.code());
        if (branchRepository.existsByHospitalIdAndCodeIgnoreCase(hospitalId, code)) {
            throw new DuplicateResourceException("A branch with this code already exists in this hospital.");
        }
        User actor = requireActor(actorEmail);

        Branch branch = new Branch();
        branch.setHospital(hospital);
        apply(branch, request, code);
        branch.setEnabled(true);
        try {
            branch = branchRepository.saveAndFlush(branch);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("A branch with this code already exists in this hospital.");
        }

        auditService.record(actor, "BRANCH_CREATED", "BRANCH", String.valueOf(branch.getId()),
                Map.of("hospitalId", hospitalId, "name", branch.getName(), "code", branch.getCode()), ipAddress);
        return BranchResponse.from(branch, 0);
    }

    @Transactional
    public BranchResponse updateBranch(Long id, BranchRequest request, String actorEmail, String ipAddress) {
        Branch branch = requireBranch(id);
        String code = normalizeCode(request.code());
        Long hospitalId = branch.getHospital().getId();
        if (!branch.getCode().equalsIgnoreCase(code)
                && branchRepository.existsByHospitalIdAndCodeIgnoreCase(hospitalId, code)) {
            throw new DuplicateResourceException("A branch with this code already exists in this hospital.");
        }
        User actor = requireActor(actorEmail);

        apply(branch, request, code);
        try {
            branch = branchRepository.saveAndFlush(branch);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("A branch with this code already exists in this hospital.");
        }

        auditService.record(actor, "BRANCH_UPDATED", "BRANCH", String.valueOf(branch.getId()),
                Map.of("hospitalId", hospitalId, "name", branch.getName(), "code", branch.getCode()), ipAddress);
        return BranchResponse.from(branch, departmentRepository.countByBranchId(branch.getId()));
    }

    @Transactional
    public BranchResponse setBranchEnabled(Long id, boolean enabled, String actorEmail, String ipAddress) {
        Branch branch = requireBranch(id);
        User actor = requireActor(actorEmail);

        branch.setEnabled(enabled);
        branch = branchRepository.save(branch);

        auditService.record(actor, "BRANCH_STATUS_CHANGED", "BRANCH", String.valueOf(branch.getId()),
                Map.of("enabled", enabled), ipAddress);
        return BranchResponse.from(branch, departmentRepository.countByBranchId(branch.getId()));
    }

    private Hospital requireHospital(Long id) {
        return hospitalRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found."));
    }

    private Branch requireBranch(Long id) {
        return branchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Branch not found."));
    }

    private User requireActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
    }

    private void apply(Hospital hospital, HospitalRequest request, String code) {
        hospital.setName(request.name().trim());
        hospital.setCode(code);
        hospital.setDescription(trimToNull(request.description()));
        hospital.setAddress(trimToNull(request.address()));
        hospital.setCity(trimToNull(request.city()));
        hospital.setState(trimToNull(request.state()));
        hospital.setPhone(trimToNull(request.phone()));
        hospital.setEmail(trimToNull(request.email()));
    }

    private void apply(Branch branch, BranchRequest request, String code) {
        branch.setName(request.name().trim());
        branch.setCode(code);
        branch.setAddress(trimToNull(request.address()));
        branch.setCity(trimToNull(request.city()));
        branch.setState(trimToNull(request.state()));
        branch.setPhone(trimToNull(request.phone()));
        branch.setEmail(trimToNull(request.email()));
    }

    static String normalizeCode(String code) {
        return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
