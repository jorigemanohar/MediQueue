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

import com.mediqueue.mediqueue.dto.DepartmentRequest;
import com.mediqueue.mediqueue.dto.DepartmentResponse;
import com.mediqueue.mediqueue.entity.Branch;
import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.Hospital;
import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.DuplicateResourceException;
import com.mediqueue.mediqueue.exception.ResourceNotFoundException;
import com.mediqueue.mediqueue.repository.BranchRepository;
import com.mediqueue.mediqueue.repository.DepartmentRepository;
import com.mediqueue.mediqueue.repository.DoctorRepository;
import com.mediqueue.mediqueue.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class DepartmentServiceTest {

    private static final String IP = "127.0.0.1";
    private static final String ADMIN_EMAIL = "admin@mediqueue.test";

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private BranchRepository branchRepository;

    @Mock
    private DoctorRepository doctorRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

    private DepartmentService departmentService;
    private User admin;
    private Branch branch;

    @BeforeEach
    void setUp() {
        departmentService = new DepartmentService(departmentRepository, branchRepository, doctorRepository,
                userRepository, auditService);
        admin = new User();
        admin.setId(1L);
        admin.setEmail(ADMIN_EMAIL);
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);

        Hospital hospital = new Hospital();
        hospital.setId(10L);
        hospital.setName("Sunrise Hospital");
        branch = new Branch();
        branch.setId(20L);
        branch.setName("Kothrud Branch");
        branch.setHospital(hospital);
    }

    @Test
    void createDepartmentRejectsDuplicateCodeInBranch() {
        when(branchRepository.findById(20L)).thenReturn(Optional.of(branch));
        when(departmentRepository.existsByBranchIdAndCodeIgnoreCase(20L, "CARDIO")).thenReturn(true);

        assertThatThrownBy(() -> departmentService.createDepartment(20L,
                new DepartmentRequest("Cardiology", "cardio", null), ADMIN_EMAIL, IP))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("already exists in this branch");

        verify(departmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void createDepartmentCreatesDepartmentAndAudits() {
        when(branchRepository.findById(20L)).thenReturn(Optional.of(branch));
        when(departmentRepository.existsByBranchIdAndCodeIgnoreCase(20L, "CARDIO")).thenReturn(false);
        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(admin));
        when(departmentRepository.saveAndFlush(any(Department.class))).thenAnswer(invocation -> {
            Department department = invocation.getArgument(0);
            department.setId(30L);
            return department;
        });

        DepartmentResponse response = departmentService.createDepartment(20L,
                new DepartmentRequest(" Cardiology ", "cardio", " Heart care "), ADMIN_EMAIL, IP);

        assertThat(response.id()).isEqualTo(30L);
        assertThat(response.branchId()).isEqualTo(20L);
        assertThat(response.branchName()).isEqualTo("Kothrud Branch");
        assertThat(response.hospitalName()).isEqualTo("Sunrise Hospital");
        assertThat(response.code()).isEqualTo("CARDIO");
        assertThat(response.name()).isEqualTo("Cardiology");
        assertThat(response.description()).isEqualTo("Heart care");
        assertThat(response.doctorCount()).isZero();
        verify(auditService).record(eq(admin), eq("DEPARTMENT_CREATED"), eq("DEPARTMENT"), eq("30"),
                anyMap(), eq(IP));
    }

    @Test
    void listDepartmentsRejectsUnknownBranch() {
        when(branchRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> departmentService.listDepartments(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Branch not found");
    }
}
