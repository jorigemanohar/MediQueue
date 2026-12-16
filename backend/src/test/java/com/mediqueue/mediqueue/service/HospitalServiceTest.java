package com.mediqueue.mediqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.mediqueue.mediqueue.dto.BranchRequest;
import com.mediqueue.mediqueue.dto.BranchResponse;
import com.mediqueue.mediqueue.dto.HospitalRequest;
import com.mediqueue.mediqueue.dto.HospitalResponse;
import com.mediqueue.mediqueue.entity.Branch;
import com.mediqueue.mediqueue.entity.Hospital;
import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.DuplicateResourceException;
import com.mediqueue.mediqueue.exception.ResourceNotFoundException;
import com.mediqueue.mediqueue.repository.BranchRepository;
import com.mediqueue.mediqueue.repository.DepartmentRepository;
import com.mediqueue.mediqueue.repository.HospitalRepository;
import com.mediqueue.mediqueue.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class HospitalServiceTest {

    private static final String IP = "127.0.0.1";
    private static final String ADMIN_EMAIL = "admin@mediqueue.test";

    @Mock
    private HospitalRepository hospitalRepository;

    @Mock
    private BranchRepository branchRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

    private HospitalService hospitalService;
    private User admin;

    @BeforeEach
    void setUp() {
        hospitalService = new HospitalService(hospitalRepository, branchRepository, departmentRepository,
                userRepository, auditService);
        admin = new User();
        admin.setId(1L);
        admin.setEmail(ADMIN_EMAIL);
        admin.setFullName("System Administrator");
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);
    }

    private HospitalRequest hospitalRequest(String name, String code) {
        return new HospitalRequest(name, code, " Description ", " Address ", " Pune ", " Maharashtra ",
                "020-4000 1234", "contact@sunrisehospital.test");
    }

    @Test
    void createHospitalNormalizesCodeAndAudits() {
        when(hospitalRepository.existsByCodeIgnoreCase("SUNRISE")).thenReturn(false);
        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(admin));
        when(hospitalRepository.saveAndFlush(any(Hospital.class))).thenAnswer(invocation -> {
            Hospital hospital = invocation.getArgument(0);
            hospital.setId(10L);
            return hospital;
        });

        HospitalResponse response = hospitalService.createHospital(
                hospitalRequest(" Sunrise Hospital ", "sunrise"), ADMIN_EMAIL, IP);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.name()).isEqualTo("Sunrise Hospital");
        assertThat(response.code()).isEqualTo("SUNRISE");
        assertThat(response.city()).isEqualTo("Pune");
        assertThat(response.enabled()).isTrue();
        verify(auditService).record(eq(admin), eq("HOSPITAL_CREATED"), eq("HOSPITAL"), eq("10"), anyMap(), eq(IP));
    }

    @Test
    void createHospitalRejectsDuplicateCode() {
        when(hospitalRepository.existsByCodeIgnoreCase("SUNRISE")).thenReturn(true);

        assertThatThrownBy(() -> hospitalService.createHospital(
                hospitalRequest("Sunrise", "SUNRISE"), ADMIN_EMAIL, IP))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("code already exists");

        verify(hospitalRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateHospitalRejectsUnknownHospital() {
        when(hospitalRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> hospitalService.updateHospital(99L,
                hospitalRequest("Sunrise", "SUNRISE"), ADMIN_EMAIL, IP))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Hospital not found");
    }

    @Test
    void setHospitalEnabledTogglesFlagAndAudits() {
        Hospital hospital = new Hospital();
        hospital.setId(10L);
        hospital.setName("Sunrise Hospital");
        hospital.setCode("SUNRISE");
        hospital.setEnabled(true);
        when(hospitalRepository.findById(10L)).thenReturn(Optional.of(hospital));
        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(admin));
        when(hospitalRepository.save(any(Hospital.class))).thenAnswer(invocation -> invocation.getArgument(0));

        HospitalResponse response = hospitalService.setHospitalEnabled(10L, false, ADMIN_EMAIL, IP);

        assertThat(response.enabled()).isFalse();
        assertThat(hospital.isEnabled()).isFalse();
        verify(auditService).record(eq(admin), eq("HOSPITAL_STATUS_CHANGED"), eq("HOSPITAL"), eq("10"),
                anyMap(), eq(IP));
    }

    @Test
    void createBranchRejectsDuplicateCodeWithinHospital() {
        Hospital hospital = new Hospital();
        hospital.setId(10L);
        hospital.setName("Sunrise Hospital");
        when(hospitalRepository.findById(10L)).thenReturn(Optional.of(hospital));
        when(branchRepository.existsByHospitalIdAndCodeIgnoreCase(10L, "MAIN")).thenReturn(true);

        BranchRequest request = new BranchRequest("Main Branch", "main", null, null, null, null, null);
        assertThatThrownBy(() -> hospitalService.createBranch(10L, request, ADMIN_EMAIL, IP))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("already exists in this hospital");

        verify(branchRepository, never()).saveAndFlush(any());
    }

    @Test
    void createBranchCreatesBranchAndAudits() {
        Hospital hospital = new Hospital();
        hospital.setId(10L);
        hospital.setName("Sunrise Hospital");
        when(hospitalRepository.findById(10L)).thenReturn(Optional.of(hospital));
        when(branchRepository.existsByHospitalIdAndCodeIgnoreCase(10L, "KOTHRUD")).thenReturn(false);
        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(admin));
        when(branchRepository.saveAndFlush(any(Branch.class))).thenAnswer(invocation -> {
            Branch branch = invocation.getArgument(0);
            branch.setId(20L);
            return branch;
        });

        BranchRequest request = new BranchRequest(" Kothrud Branch ", "kothrud", " Karve Road ",
                " Pune ", " Maharashtra ", "020-4000 1234", "kothrud@sunrisehospital.test");
        BranchResponse response = hospitalService.createBranch(10L, request, ADMIN_EMAIL, IP);

        assertThat(response.id()).isEqualTo(20L);
        assertThat(response.hospitalId()).isEqualTo(10L);
        assertThat(response.hospitalName()).isEqualTo("Sunrise Hospital");
        assertThat(response.code()).isEqualTo("KOTHRUD");
        assertThat(response.name()).isEqualTo("Kothrud Branch");
        assertThat(response.departmentCount()).isZero();
        verify(auditService).record(eq(admin), eq("BRANCH_CREATED"), eq("BRANCH"), eq("20"), anyMap(), eq(IP));
    }
}
