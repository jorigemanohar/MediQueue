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
import org.springframework.security.crypto.password.PasswordEncoder;

import com.mediqueue.mediqueue.dto.CreateStaffRequest;
import com.mediqueue.mediqueue.dto.UserResponse;
import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.BadRequestException;
import com.mediqueue.mediqueue.exception.DuplicateResourceException;
import com.mediqueue.mediqueue.repository.AuditLogRepository;
import com.mediqueue.mediqueue.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    private static final String IP = "127.0.0.1";
    private static final String ADMIN_EMAIL = "admin@mediqueue.test";

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditLogRepository auditLogRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuditService auditService;

    private AdminUserService adminUserService;
    private User admin;

    @BeforeEach
    void setUp() {
        adminUserService = new AdminUserService(userRepository, auditLogRepository, passwordEncoder, auditService);
        admin = new User();
        admin.setId(1L);
        admin.setEmail(ADMIN_EMAIL);
        admin.setFullName("System Administrator");
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);
        admin.setPasswordHash("hashed-admin");
    }

    @Test
    void createStaffRejectsPatientRole() {
        assertThatThrownBy(() -> adminUserService.createStaff(
                new CreateStaffRequest("New Patient", "new@example.com", null, "Staff1234", Role.PATIENT), ADMIN_EMAIL, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("self-register");

        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void createStaffRejectsDuplicateEmail() {
        when(userRepository.existsByEmailIgnoreCase("ravi@hospital.test")).thenReturn(true);

        assertThatThrownBy(() -> adminUserService.createStaff(
                new CreateStaffRequest("Ravi Reception", "Ravi@Hospital.test", null, "Staff1234", Role.RECEPTIONIST), ADMIN_EMAIL, IP))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void createStaffCreatesAccountAndAudits() {
        when(userRepository.existsByEmailIgnoreCase("ravi@hospital.test")).thenReturn(false);
        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(admin));
        when(passwordEncoder.encode("Staff1234")).thenReturn("hashed-staff");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(20L);
            return user;
        });

        UserResponse response = adminUserService.createStaff(
                new CreateStaffRequest(" Ravi Reception ", "Ravi@Hospital.test", " 9876501111 ", "Staff1234", Role.RECEPTIONIST),
                ADMIN_EMAIL, IP);

        assertThat(response.id()).isEqualTo(20L);
        assertThat(response.email()).isEqualTo("ravi@hospital.test");
        assertThat(response.role()).isEqualTo(Role.RECEPTIONIST);
        assertThat(response.enabled()).isTrue();
        verify(passwordEncoder).encode("Staff1234");
        verify(auditService).record(eq(admin), eq("STAFF_CREATED"), eq("USER"), eq("20"), anyMap(), eq(IP));
    }

    @Test
    void setEnabledRejectsDisablingOwnAccount() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> adminUserService.setEnabled(1L, false, ADMIN_EMAIL, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("your own account");

        verify(userRepository, never()).save(any());
    }

    @Test
    void setEnabledRejectsDisablingLastActiveAdministrator() {
        User otherAdmin = new User();
        otherAdmin.setId(2L);
        otherAdmin.setEmail("second.admin@mediqueue.test");
        otherAdmin.setRole(Role.ADMIN);
        otherAdmin.setEnabled(true);
        when(userRepository.findById(2L)).thenReturn(Optional.of(otherAdmin));
        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(admin));
        when(userRepository.countByRoleAndEnabledTrue(Role.ADMIN)).thenReturn(1L);

        assertThatThrownBy(() -> adminUserService.setEnabled(2L, false, ADMIN_EMAIL, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("At least one active administrator");

        verify(userRepository, never()).save(any());
    }

    @Test
    void setEnabledDisablesStaffAccountAndAudits() {
        User staff = new User();
        staff.setId(21L);
        staff.setEmail("ravi@hospital.test");
        staff.setRole(Role.RECEPTIONIST);
        staff.setEnabled(true);
        when(userRepository.findById(21L)).thenReturn(Optional.of(staff));
        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(admin));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = adminUserService.setEnabled(21L, false, ADMIN_EMAIL, IP);

        assertThat(response.enabled()).isFalse();
        assertThat(staff.isEnabled()).isFalse();
        verify(auditService).record(eq(admin), eq("USER_STATUS_CHANGED"), eq("USER"), eq("21"), anyMap(), eq(IP));
    }
}
