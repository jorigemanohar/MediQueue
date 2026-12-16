package com.mediqueue.mediqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.mediqueue.mediqueue.dto.ChangePasswordRequest;
import com.mediqueue.mediqueue.dto.PatientProfileResponse;
import com.mediqueue.mediqueue.dto.ProfileUpdateRequest;
import com.mediqueue.mediqueue.entity.Gender;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.BadRequestException;
import com.mediqueue.mediqueue.repository.PatientRepository;
import com.mediqueue.mediqueue.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class PatientServiceTest {

    private static final String IP = "127.0.0.1";
    private static final String EMAIL = "asha.rao@example.com";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuditService auditService;

    private PatientService patientService;
    private User user;
    private Patient patient;

    @BeforeEach
    void setUp() {
        patientService = new PatientService(userRepository, patientRepository, passwordEncoder, auditService);

        user = new User();
        user.setId(3L);
        user.setEmail(EMAIL);
        user.setFullName("Asha Rao");
        user.setPhone("9876543210");
        user.setRole(Role.PATIENT);
        user.setPasswordHash("hashed-current");

        patient = new Patient();
        patient.setUser(user);
    }

    @Test
    void getProfileReturnsMappedPatientProfile() {
        patient.setBloodGroup("O+");
        patient.setGender(Gender.FEMALE);
        patient.setDateOfBirth(LocalDate.of(1995, 4, 12));
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user));
        when(patientRepository.findByUserId(3L)).thenReturn(Optional.of(patient));

        PatientProfileResponse profile = patientService.getProfile(EMAIL);

        assertThat(profile.email()).isEqualTo(EMAIL);
        assertThat(profile.fullName()).isEqualTo("Asha Rao");
        assertThat(profile.bloodGroup()).isEqualTo("O+");
        assertThat(profile.gender()).isEqualTo(Gender.FEMALE);
        assertThat(profile.dateOfBirth()).isEqualTo(LocalDate.of(1995, 4, 12));
    }

    @Test
    void updateProfileSavesTrimmedValuesAndAudits() {
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user));
        when(patientRepository.findByUserId(3L)).thenReturn(Optional.of(patient));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(patientRepository.save(any(Patient.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PatientProfileResponse response = patientService.updateProfile(EMAIL, new ProfileUpdateRequest(
                "  Asha Rao-Kulkarni  ", " 9876500000 ", LocalDate.of(1995, 4, 12), Gender.FEMALE,
                "O+", " 12 Lake View Road ", " Ravi Rao ", " 9876511111 "), IP);

        assertThat(user.getFullName()).isEqualTo("Asha Rao-Kulkarni");
        assertThat(user.getPhone()).isEqualTo("9876500000");
        assertThat(patient.getBloodGroup()).isEqualTo("O+");
        assertThat(patient.getAddress()).isEqualTo("12 Lake View Road");
        assertThat(patient.getEmergencyContactName()).isEqualTo("Ravi Rao");
        assertThat(patient.getEmergencyContactPhone()).isEqualTo("9876511111");
        assertThat(response.fullName()).isEqualTo("Asha Rao-Kulkarni");
        assertThat(response.emergencyContactName()).isEqualTo("Ravi Rao");
        verify(auditService).record(eq(user), eq("PROFILE_UPDATED"), eq("PATIENT"), any(), anyMap(), eq(IP));
    }

    @Test
    void changePasswordRejectsWrongCurrentPassword() {
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("WrongPass1", "hashed-current")).thenReturn(false);

        assertThatThrownBy(() -> patientService.changePassword(EMAIL,
                new ChangePasswordRequest("WrongPass1", "NewSecret123"), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Current password is incorrect.");

        verify(userRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void changePasswordRejectsReusingCurrentPassword() {
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("SamePass123", "hashed-current")).thenReturn(true);

        assertThatThrownBy(() -> patientService.changePassword(EMAIL,
                new ChangePasswordRequest("SamePass123", "SamePass123"), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("New password must be different from the current password.");

        verify(userRepository, never()).save(any());
    }

    @Test
    void changePasswordEncodesNewPasswordAndAudits() {
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Current123", "hashed-current")).thenReturn(true);
        when(passwordEncoder.matches("NewSecret123", "hashed-current")).thenReturn(false);
        when(passwordEncoder.encode("NewSecret123")).thenReturn("hashed-new");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        patientService.changePassword(EMAIL, new ChangePasswordRequest("Current123", "NewSecret123"), IP);

        assertThat(user.getPasswordHash()).isEqualTo("hashed-new");
        verify(auditService).record(eq(user), eq("PASSWORD_CHANGED"), eq("USER"), eq("3"), anyMap(), eq(IP));
    }
}
