package com.mediqueue.mediqueue.service;

import java.util.Locale;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mediqueue.mediqueue.dto.AuditLogResponse;
import com.mediqueue.mediqueue.dto.CreateStaffRequest;
import com.mediqueue.mediqueue.dto.UserResponse;
import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.BadRequestException;
import com.mediqueue.mediqueue.exception.DuplicateResourceException;
import com.mediqueue.mediqueue.exception.ResourceNotFoundException;
import com.mediqueue.mediqueue.repository.AuditLogRepository;
import com.mediqueue.mediqueue.repository.UserRepository;
import com.mediqueue.mediqueue.repository.UserSpecifications;

@Service
public class AdminUserService {

    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public AdminUserService(UserRepository userRepository,
                            AuditLogRepository auditLogRepository,
                            PasswordEncoder passwordEncoder,
                            AuditService auditService) {
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> listUsers(Role role, String query, Pageable pageable) {
        String trimmedQuery = query == null || query.isBlank() ? null : query.trim();
        return userRepository.findAll(UserSpecifications.matches(role, trimmedQuery), pageable)
                .map(UserResponse::from);
    }

    @Transactional
    public UserResponse createStaff(CreateStaffRequest request, String actorEmail, String ipAddress) {
        if (!request.role().isStaff()) {
            throw new BadRequestException("Patient accounts must self-register through the public registration endpoint.");
        }
        if (request.role() == Role.DOCTOR) {
            throw new BadRequestException("Doctor accounts must be created from the Doctors management endpoint so their clinical profile is created together.");
        }

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("An account with this email already exists.");
        }

        User actor = requireUser(actorEmail);

        User user = new User();
        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setPhone(trimToNull(request.phone()));
        user.setRole(request.role());
        user.setEnabled(true);
        user.setPasswordHash(passwordEncoder.encode(request.password()));

        try {
            user = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("An account with this email already exists.");
        }

        auditService.record(actor, "STAFF_CREATED", "USER", String.valueOf(user.getId()),
                Map.of("role", user.getRole().name(), "email", user.getEmail()), ipAddress);

        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse setEnabled(Long userId, boolean enabled, String actorEmail, String ipAddress) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        User actor = requireUser(actorEmail);

        if (user.getId().equals(actor.getId()) && !enabled) {
            throw new BadRequestException("You cannot disable your own account.");
        }
        if (!enabled && user.getRole() == Role.ADMIN && user.isEnabled()
                && userRepository.countByRoleAndEnabledTrue(Role.ADMIN) <= 1) {
            throw new BadRequestException("At least one active administrator is required.");
        }

        user.setEnabled(enabled);
        user = userRepository.save(user);

        auditService.record(actor, "USER_STATUS_CHANGED", "USER", String.valueOf(user.getId()),
                Map.of("enabled", enabled), ipAddress);

        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> listAuditLogs(String action, Pageable pageable) {
        String trimmedAction = action == null || action.isBlank() ? null : action.trim();
        if (trimmedAction == null) {
            return auditLogRepository.findAll(pageable).map(AuditLogResponse::from);
        }
        return auditLogRepository.findByActionContainingIgnoreCase(trimmedAction, pageable)
                .map(AuditLogResponse::from);
    }

    private User requireUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
