package com.mediqueue.mediqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Date;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.mediqueue.mediqueue.dto.AuthResponse;
import com.mediqueue.mediqueue.dto.LoginRequest;
import com.mediqueue.mediqueue.dto.RegisterRequest;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.AccountDisabledException;
import com.mediqueue.mediqueue.exception.DuplicateResourceException;
import com.mediqueue.mediqueue.exception.InvalidCredentialsException;
import com.mediqueue.mediqueue.repository.PatientRepository;
import com.mediqueue.mediqueue.repository.UserRepository;
import com.mediqueue.mediqueue.security.JwtService;
import com.mediqueue.mediqueue.security.TokenDenylistService;

import io.jsonwebtoken.Claims;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String IP = "127.0.0.1";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private TokenDenylistService tokenDenylistService;

    @Mock
    private AuditService auditService;

    @Mock
    private NotificationService notificationService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, patientRepository, passwordEncoder,
                jwtService, tokenDenylistService, auditService, notificationService);
    }

    private User existingUser(boolean enabled) {
        User user = new User();
        user.setId(5L);
        user.setEmail("asha.rao@example.com");
        user.setFullName("Asha Rao");
        user.setPhone("9876543210");
        user.setRole(Role.PATIENT);
        user.setEnabled(enabled);
        user.setPasswordHash("hashed-password");
        return user;
    }

    @Test
    void registerCreatesPatientAccountAndReturnsToken() {
        when(userRepository.existsByEmailIgnoreCase("asha.rao@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Secret123")).thenReturn("hashed-password");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(11L);
            return user;
        });
        when(jwtService.generateToken(any(User.class))).thenReturn("jwt-token");
        when(jwtService.getExpirationMs()).thenReturn(900_000L);

        AuthResponse response = authService.register(
                new RegisterRequest("  Asha Rao  ", " Asha.Rao@Example.com ", "9876543210", "Secret123"), IP);

        assertThat(response.accessToken()).isEqualTo("jwt-token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresInSeconds()).isEqualTo(900L);
        assertThat(response.user().role()).isEqualTo(Role.PATIENT);
        assertThat(response.user().email()).isEqualTo("asha.rao@example.com");
        assertThat(response.user().fullName()).isEqualTo("Asha Rao");
        assertThat(response.user().enabled()).isTrue();
        verify(patientRepository).save(any(Patient.class));
        verify(auditService).record(any(User.class), eq("USER_REGISTERED"), eq("USER"), eq("11"), anyMap(), eq(IP));
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmailIgnoreCase("asha.rao@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("Asha Rao", "asha.rao@example.com", null, "Secret123"), IP))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("already exists");

        verify(userRepository, never()).saveAndFlush(any());
        verify(patientRepository, never()).save(any());
    }

    @Test
    void loginSuccessUpdatesLastLoginAndReturnsToken() {
        User user = existingUser(true);
        when(userRepository.findByEmailIgnoreCase("asha.rao@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Secret123", "hashed-password")).thenReturn(true);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.generateToken(any(User.class))).thenReturn("jwt-token");
        when(jwtService.getExpirationMs()).thenReturn(900_000L);

        AuthResponse response = authService.login(new LoginRequest("ASHA.RAO@example.com", "Secret123"), IP);

        assertThat(response.accessToken()).isEqualTo("jwt-token");
        assertThat(response.user().role()).isEqualTo(Role.PATIENT);
        assertThat(user.getLastLoginAt()).isNotNull();
        verify(auditService).record(eq(user), eq("LOGIN_SUCCESS"), eq("USER"), eq("5"), anyMap(), eq(IP));
    }

    @Test
    void loginWithWrongPasswordThrowsInvalidCredentials() {
        User user = existingUser(true);
        when(userRepository.findByEmailIgnoreCase("asha.rao@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("WrongPass1", "hashed-password")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("asha.rao@example.com", "WrongPass1"), IP))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid email or password.");

        verify(auditService).record(eq(user), eq("LOGIN_FAILED"), eq("USER"), eq("5"), anyMap(), eq(IP));
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    void loginWithUnknownEmailThrowsInvalidCredentials() {
        when(userRepository.findByEmailIgnoreCase("ghost@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("ghost@example.com", "Secret123"), IP))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid email or password.");

        verify(auditService).record(isNull(), eq("LOGIN_FAILED"), eq("USER"), isNull(), anyMap(), eq(IP));
    }

    @Test
    void loginOnDisabledAccountThrowsAccountDisabled() {
        User user = existingUser(false);
        when(userRepository.findByEmailIgnoreCase("asha.rao@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Secret123", "hashed-password")).thenReturn(true);

        assertThatThrownBy(() -> authService.login(new LoginRequest("asha.rao@example.com", "Secret123"), IP))
                .isInstanceOf(AccountDisabledException.class)
                .hasMessageContaining("disabled");

        verify(auditService).record(eq(user), eq("LOGIN_FAILED"), eq("USER"), eq("5"), anyMap(), eq(IP));
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    void logoutDeniesTokenInDenylist() {
        Claims claims = mock(Claims.class);
        Instant expiry = Instant.now().plusSeconds(600).truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
        when(claims.getId()).thenReturn("jti-123");
        when(claims.getExpiration()).thenReturn(Date.from(expiry));
        when(jwtService.parseClaims("raw-token")).thenReturn(claims);
        User user = existingUser(true);
        when(userRepository.findByEmailIgnoreCase("asha.rao@example.com")).thenReturn(Optional.of(user));

        authService.logout("raw-token", "asha.rao@example.com", IP);

        verify(tokenDenylistService).deny("jti-123", expiry);
        verify(auditService).record(eq(user), eq("LOGOUT"), eq("USER"), eq("5"), anyMap(), eq(IP));
    }
}
