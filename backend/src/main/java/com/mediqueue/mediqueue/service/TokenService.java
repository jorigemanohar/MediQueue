package com.mediqueue.mediqueue.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mediqueue.mediqueue.dto.CheckInSummary;
import com.mediqueue.mediqueue.dto.ScheduleResponse;
import com.mediqueue.mediqueue.dto.TokenDetailResponse;
import com.mediqueue.mediqueue.dto.TokenResponse;
import com.mediqueue.mediqueue.dto.WalkInTokenRequest;
import com.mediqueue.mediqueue.entity.Appointment;
import com.mediqueue.mediqueue.entity.AppointmentStatus;
import com.mediqueue.mediqueue.entity.CheckIn;
import com.mediqueue.mediqueue.entity.CheckInMethod;
import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.DoctorSchedule;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.QueueToken;
import com.mediqueue.mediqueue.entity.TokenSource;
import com.mediqueue.mediqueue.entity.TokenStatus;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.BadRequestException;
import com.mediqueue.mediqueue.exception.DuplicateResourceException;
import com.mediqueue.mediqueue.exception.ResourceNotFoundException;
import com.mediqueue.mediqueue.repository.CheckInRepository;
import com.mediqueue.mediqueue.repository.DoctorRepository;
import com.mediqueue.mediqueue.repository.DoctorScheduleRepository;
import com.mediqueue.mediqueue.repository.PatientRepository;
import com.mediqueue.mediqueue.repository.QueueTokenRepository;
import com.mediqueue.mediqueue.repository.QueueTokenSpecifications;
import com.mediqueue.mediqueue.repository.UserRepository;

@Service
public class TokenService {

    private static final int MAX_CLOSE_REASON_LENGTH = 200;

    private final QueueTokenRepository tokenRepository;
    private final CheckInRepository checkInRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final DoctorScheduleRepository scheduleRepository;
    private final UserRepository userRepository;
    private final QrCodeService qrCodeService;
    private final AuditService auditService;
    private final QueueService queueService;
    private final NotificationService notificationService;
    private final Clock clock;

    public TokenService(QueueTokenRepository tokenRepository,
                        CheckInRepository checkInRepository,
                        PatientRepository patientRepository,
                        DoctorRepository doctorRepository,
                        DoctorScheduleRepository scheduleRepository,
                        UserRepository userRepository,
                        QrCodeService qrCodeService,
                        AuditService auditService,
                        QueueService queueService,
                        NotificationService notificationService,
                        Clock clock) {
        this.tokenRepository = tokenRepository;
        this.checkInRepository = checkInRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.scheduleRepository = scheduleRepository;
        this.userRepository = userRepository;
        this.qrCodeService = qrCodeService;
        this.auditService = auditService;
        this.queueService = queueService;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    // ---- Appointment lifecycle hooks ----

    @Transactional
    public QueueToken issueForAppointment(Appointment appointment, User actor, String ipAddress) {
        Doctor doctor = lockDoctor(appointment.getDoctor().getId());
        return createToken(appointment.getPatient(), doctor, appointment.getAppointmentDate(),
                TokenSource.APPOINTMENT, appointment, TokenStatus.WAITING, null, actor, ipAddress);
    }

    @Transactional
    public void cancelActiveForAppointment(Appointment appointment, String reason, User actor, String ipAddress) {
        for (QueueToken token : activeTokensFor(appointment.getId())) {
            closeToken(token, TokenStatus.CANCELLED, reason, "TOKEN_CANCELLED", actor, ipAddress);
        }
    }

    @Transactional
    public void syncWithAppointmentStatus(Appointment appointment, AppointmentStatus appointmentStatus,
                                          User actor, String ipAddress) {
        TokenStatus target = appointmentStatus == AppointmentStatus.COMPLETED
                ? TokenStatus.COMPLETED
                : TokenStatus.NO_SHOW;
        String reason = target == TokenStatus.COMPLETED ? "Appointment completed" : "Appointment marked no-show";
        for (QueueToken token : activeTokensFor(appointment.getId())) {
            closeToken(token, target, reason, "TOKEN_STATUS_UPDATED", actor, ipAddress);
        }
    }

    // ---- Patient portal ----

    @Transactional(readOnly = true)
    public Page<TokenResponse> listForPatient(String email, String scope, int page, int size) {
        Patient patient = requirePatient(email);
        String normalizedScope = normalizeScope(scope);
        Sort sort = "upcoming".equals(normalizedScope)
                ? Sort.by(Sort.Order.asc("tokenDate"), Sort.Order.asc("sequenceNumber"))
                : Sort.by(Sort.Order.desc("tokenDate"), Sort.Order.desc("sequenceNumber"));
        Pageable pageable = PageRequest.of(clampPage(page), clampSize(size), sort);
        return tokenRepository
                .findAll(QueueTokenSpecifications.forPatient(patient.getId(), normalizedScope, LocalDate.now(clock)),
                        pageable)
                .map(TokenResponse::from);
    }

    @Transactional(readOnly = true)
    public TokenDetailResponse getForPatient(String email, Long tokenId) {
        Patient patient = requirePatient(email);
        QueueToken token = tokenRepository.findByIdAndPatientId(tokenId, patient.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Token not found."));
        return toDetail(token);
    }

    // ---- Reception ----

    @Transactional(readOnly = true)
    public Page<TokenResponse> listForReception(LocalDate date, Long doctorId, TokenStatus status,
                                                TokenSource source, String query, int page, int size) {
        Pageable pageable = PageRequest.of(clampPage(page), clampSize(size),
                Sort.by(Sort.Order.asc("tokenDate"), Sort.Order.asc("doctor.id"), Sort.Order.asc("sequenceNumber")));
        return tokenRepository
                .findAll(QueueTokenSpecifications.forReception(date, doctorId, status, source, query), pageable)
                .map(TokenResponse::from);
    }

    @Transactional(readOnly = true)
    public TokenDetailResponse getForReception(Long tokenId) {
        QueueToken token = tokenRepository.findById(tokenId)
                .orElseThrow(() -> new ResourceNotFoundException("Token not found."));
        return toDetail(token);
    }

    @Transactional
    public TokenDetailResponse issueWalkIn(String receptionistEmail, WalkInTokenRequest request, String ipAddress) {
        User actor = requireActor(receptionistEmail);
        Patient patient = patientRepository.findById(request.patientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found."));
        if (!patient.getUser().isEnabled()) {
            throw new BadRequestException("This patient account is disabled and cannot receive tokens.");
        }
        Doctor visibleDoctor = doctorRepository.findById(request.doctorId())
                .filter(Doctor::isEnabled)
                .filter(doctor -> isVisible(doctor.getDepartment()))
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found."));

        LocalDate today = LocalDate.now(clock);
        int dayOfWeek = today.getDayOfWeek().getValue();
        List<DoctorSchedule> daySchedules = scheduleRepository
                .findByDoctorIdAndEnabledTrueOrderByDayOfWeekAscStartTimeAsc(visibleDoctor.getId()).stream()
                .filter(schedule -> schedule.getDayOfWeek() == dayOfWeek)
                .toList();
        String doctorName = visibleDoctor.getUser().getFullName();
        if (daySchedules.isEmpty()) {
            throw new BadRequestException(doctorName + " has no consultation hours today. Walk-in tokens cannot be issued.");
        }
        int dailyCapacity = daySchedules.stream()
                .mapToInt(schedule -> Math.min(ScheduleResponse.slotsPerDay(schedule), schedule.getMaxTokens()))
                .sum();

        Doctor doctor = lockDoctor(visibleDoctor.getId());
        long issuedToday = tokenRepository.countByDoctorIdAndTokenDateAndStatusNot(
                doctor.getId(), today, TokenStatus.CANCELLED);
        if (issuedToday >= dailyCapacity) {
            throw new DuplicateResourceException("Today's token limit for " + doctorName
                    + " has been reached (" + dailyCapacity + " tokens).");
        }

        Instant now = Instant.now(clock);
        QueueToken token = createToken(patient, doctor, today, TokenSource.WALK_IN, null,
                TokenStatus.CHECKED_IN, now, actor, ipAddress);

        CheckIn checkIn = new CheckIn();
        checkIn.setToken(token);
        checkIn.setAppointment(null);
        checkIn.setPatient(patient);
        checkIn.setDoctor(doctor);
        checkIn.setMethod(CheckInMethod.WALK_IN);
        checkIn.setCheckedInBy(actor);
        checkIn.setCheckedInAt(now);
        checkInRepository.saveAndFlush(checkIn);

        Map<String, Object> details = new HashMap<>();
        details.put("tokenNumber", token.getTokenNumber());
        details.put("patientId", patient.getId());
        details.put("doctorId", doctor.getId());
        details.put("tokenDate", today.toString());
        details.put("method", CheckInMethod.WALK_IN.name());
        auditService.record(actor, "TOKEN_CHECKED_IN", "QUEUE_TOKEN", String.valueOf(token.getId()),
                details, ipAddress);
        notificationService.walkInTokenIssued(token);

        return toDetail(token);
    }

    // ---- Internal helpers ----

    private List<QueueToken> activeTokensFor(Long appointmentId) {
        return tokenRepository.findByAppointmentIdAndStatusNot(appointmentId, TokenStatus.CANCELLED).stream()
                .filter(token -> isActive(token.getStatus()))
                .toList();
    }

    private QueueToken createToken(Patient patient, Doctor doctor, LocalDate tokenDate, TokenSource source,
                                   Appointment appointment, TokenStatus initialStatus, Instant checkedInAt,
                                   User actor, String ipAddress) {
        int nextSequence = tokenRepository
                .findTopByDoctorIdAndTokenDateOrderBySequenceNumberDesc(doctor.getId(), tokenDate)
                .map(existing -> existing.getSequenceNumber() + 1)
                .orElse(1);
        QueueToken token = new QueueToken();
        token.setSequenceNumber(nextSequence);
        token.setTokenNumber(QrCodeService.formatTokenNumber(nextSequence));
        token.setTokenDate(tokenDate);
        token.setSource(source);
        token.setAppointment(appointment);
        token.setPatient(patient);
        token.setDoctor(doctor);
        token.setStatus(initialStatus);
        token.setCheckedInAt(checkedInAt);
        try {
            token = tokenRepository.saveAndFlush(token);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("A token number conflict occurred. Please try again.");
        }

        Map<String, Object> details = new HashMap<>();
        details.put("tokenNumber", token.getTokenNumber());
        details.put("tokenDate", tokenDate.toString());
        details.put("patientId", patient.getId());
        details.put("doctorId", doctor.getId());
        details.put("source", source.name());
        details.put("status", initialStatus.name());
        if (appointment != null) {
            details.put("appointmentId", appointment.getId());
        }
        auditService.record(actor, "TOKEN_ISSUED", "QUEUE_TOKEN", String.valueOf(token.getId()), details, ipAddress);
        queueService.publishQueueUpdate(doctor.getId(), tokenDate);
        return token;
    }

    private void closeToken(QueueToken token, TokenStatus target, String reason, String auditAction,
                            User actor, String ipAddress) {
        TokenStatus previous = token.getStatus();
        token.setStatus(target);
        token.setClosedAt(Instant.now(clock));
        token.setCloseReason(truncate(reason));
        tokenRepository.saveAndFlush(token);

        Map<String, Object> details = new HashMap<>();
        details.put("tokenNumber", token.getTokenNumber());
        details.put("tokenDate", token.getTokenDate().toString());
        details.put("patientId", token.getPatient().getId());
        details.put("doctorId", token.getDoctor().getId());
        details.put("fromStatus", previous.name());
        details.put("toStatus", target.name());
        if (reason != null) {
            details.put("reason", reason);
        }
        if (token.getAppointment() != null) {
            details.put("appointmentId", token.getAppointment().getId());
        }
        auditService.record(actor, auditAction, "QUEUE_TOKEN", String.valueOf(token.getId()), details, ipAddress);
        queueService.publishQueueUpdate(token.getDoctor().getId(), token.getTokenDate());
    }

    private TokenDetailResponse toDetail(QueueToken token) {
        TokenResponse response = TokenResponse.from(token);
        String qrPayload = null;
        String qrImageDataUrl = null;
        // Only a waiting token carries a scannable QR; once checked in or closed it is spent.
        if (token.getStatus() == TokenStatus.WAITING) {
            qrPayload = qrCodeService.payloadFor(token.getId());
            qrImageDataUrl = qrCodeService.toPngDataUrl(qrPayload);
        }
        CheckInSummary checkIn = checkInRepository.findByTokenId(token.getId())
                .map(CheckInSummary::from)
                .orElse(null);
        return new TokenDetailResponse(response, qrPayload, qrImageDataUrl, checkIn);
    }

    private Doctor lockDoctor(Long doctorId) {
        return doctorRepository.findByIdForUpdate(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found."));
    }

    private boolean isActive(TokenStatus status) {
        return status == TokenStatus.WAITING
                || status == TokenStatus.CHECKED_IN
                || status == TokenStatus.IN_CONSULTATION;
    }

    private boolean isVisible(Department department) {
        return department.isEnabled() && department.getBranch().isEnabled()
                && department.getBranch().getHospital().isEnabled();
    }

    private User requireActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
    }

    private Patient requirePatient(String email) {
        User user = requireActor(email);
        return patientRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found."));
    }

    private String normalizeScope(String scope) {
        if (scope == null || scope.isBlank()) {
            return "all";
        }
        String normalized = scope.trim().toLowerCase(Locale.ROOT);
        if (!normalized.equals("all") && !normalized.equals("upcoming") && !normalized.equals("past")) {
            throw new BadRequestException("Unknown scope. Use upcoming, past or all.");
        }
        return normalized;
    }

    private int clampPage(int page) {
        return Math.max(page, 0);
    }

    private int clampSize(int size) {
        return Math.min(Math.max(size, 1), 100);
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= MAX_CLOSE_REASON_LENGTH ? trimmed : trimmed.substring(0, MAX_CLOSE_REASON_LENGTH);
    }
}
