package com.mediqueue.mediqueue.service;

import java.time.Instant;
import java.util.Locale;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mediqueue.mediqueue.dto.AuthResponse;
import com.mediqueue.mediqueue.dto.LoginRequest;
import com.mediqueue.mediqueue.dto.RegisterRequest;
import com.mediqueue.mediqueue.dto.UserResponse;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.AccountDisabledException;
import com.mediqueue.mediqueue.exception.DuplicateResourceException;
import com.mediqueue.mediqueue.exception.InvalidCredentialsException;
import com.mediqueue.mediqueue.exception.ResourceNotFoundException;
import com.mediqueue.mediqueue.repository.PatientRepository;
import com.mediqueue.mediqueue.repository.UserRepository;
import com.mediqueue.mediqueue.security.JwtService;
import com.mediqueue.mediqueue.security.TokenDenylistService;

import io.jsonwebtoken.Claims;

@Service
public class AuthService {

    private static final String INVALID_CREDENTIALS_MESSAGE = "Invalid email or password.";

    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TokenDenylistService tokenDenylistService;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public AuthService(UserRepository userRepository,
                       PatientRepository patientRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       TokenDenylistService tokenDenylistService,
                       AuditService auditService,
                       NotificationService notificationService) {
        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.tokenDenylistService = tokenDenylistService;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request, String ipAddress) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("An account with this email already exists.");
        }

        User user = new User();
        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setPhone(trimToNull(request.phone()));
        user.setRole(Role.PATIENT);
        user.setEnabled(true);
        user.setPasswordHash(passwordEncoder.encode(request.password()));

        try {
            user = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("An account with this email already exists.");
        }

        Patient patient = new Patient();
        patient.setUser(user);
        patientRepository.save(patient);

        auditService.record(user, "USER_REGISTERED", "USER", String.valueOf(user.getId()),
                Map.of("role", Role.PATIENT.name()), ipAddress);
        notificationService.welcome(user);

        return buildAuthResponse(user);
    }

    public AuthResponse login(LoginRequest request, String ipAddress) {
        String email = normalizeEmail(request.email());
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);

        if (user == null) {
            auditService.record(null, "LOGIN_FAILED", "USER", null,
                    Map.of("email", email, "reason", "unknown_email"), ipAddress);
            throw new InvalidCredentialsException(INVALID_CREDENTIALS_MESSAGE);
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            auditService.record(user, "LOGIN_FAILED", "USER", String.valueOf(user.getId()),
                    Map.of("reason", "bad_password"), ipAddress);
            throw new InvalidCredentialsException(INVALID_CREDENTIALS_MESSAGE);
        }

        if (!user.isEnabled()) {
            auditService.record(user, "LOGIN_FAILED", "USER", String.valueOf(user.getId()),
                    Map.of("reason", "account_disabled"), ipAddress);
            throw new AccountDisabledException("This account has been disabled. Please contact the hospital administrator.");
        }

        user.setLastLoginAt(Instant.now());
        user = userRepository.save(user);

        auditService.record(user, "LOGIN_SUCCESS", "USER", String.valueOf(user.getId()),
                Map.of("role", user.getRole().name()), ipAddress);

        return buildAuthResponse(user);
    }

    public void logout(String rawToken, String authenticatedEmail, String ipAddress) {
        Claims claims = jwtService.parseClaims(rawToken);
        tokenDenylistService.deny(claims.getId(), claims.getExpiration().toInstant());

        User user = userRepository.findByEmailIgnoreCase(authenticatedEmail).orElse(null);
        auditService.record(user, "LOGOUT", "USER", user != null ? String.valueOf(user.getId()) : null,
                Map.of(), ipAddress);
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String email) {
        return UserResponse.from(requireUser(email));
    }

    private User requireUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
    }

    private AuthResponse buildAuthResponse(User user) {
        String token = jwtService.generateToken(user);
        return new AuthResponse(token, "Bearer", jwtService.getExpirationMs() / 1000, UserResponse.from(user));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
