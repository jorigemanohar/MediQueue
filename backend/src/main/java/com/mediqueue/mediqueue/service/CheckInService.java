package com.mediqueue.mediqueue.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mediqueue.mediqueue.dto.CheckInResponse;
import com.mediqueue.mediqueue.dto.KioskCheckInResponse;
import com.mediqueue.mediqueue.dto.QrCheckInRequest;
import com.mediqueue.mediqueue.dto.TokenResponse;
import com.mediqueue.mediqueue.entity.CheckIn;
import com.mediqueue.mediqueue.entity.CheckInMethod;
import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.QueueToken;
import com.mediqueue.mediqueue.entity.TokenStatus;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.BadRequestException;
import com.mediqueue.mediqueue.exception.DuplicateResourceException;
import com.mediqueue.mediqueue.exception.ResourceNotFoundException;
import com.mediqueue.mediqueue.repository.CheckInRepository;
import com.mediqueue.mediqueue.repository.QueueTokenRepository;
import com.mediqueue.mediqueue.repository.UserRepository;

@Service
public class CheckInService {

    private static final DateTimeFormatter CHECK_IN_DATE_FORMAT =
            DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH);

    private static final String ALREADY_CHECKED_IN_MESSAGE = "This token has already been checked in.";

    private final QueueTokenRepository tokenRepository;
    private final CheckInRepository checkInRepository;
    private final UserRepository userRepository;
    private final QrCodeService qrCodeService;
    private final AuditService auditService;
    private final QueueService queueService;
    private final NotificationService notificationService;
    private final Clock clock;

    public CheckInService(QueueTokenRepository tokenRepository,
                          CheckInRepository checkInRepository,
                          UserRepository userRepository,
                          QrCodeService qrCodeService,
                          AuditService auditService,
                          QueueService queueService,
                          NotificationService notificationService,
                          Clock clock) {
        this.tokenRepository = tokenRepository;
        this.checkInRepository = checkInRepository;
        this.userRepository = userRepository;
        this.qrCodeService = qrCodeService;
        this.auditService = auditService;
        this.queueService = queueService;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    @Transactional
    public CheckInResponse checkInByReceptionQr(String receptionistEmail, QrCheckInRequest request, String ipAddress) {
        User actor = requireActor(receptionistEmail);
        QueueToken token = resolveTokenFromQr(request.qrPayload());
        return performCheckIn(token, CheckInMethod.RECEPTION_QR, actor, ipAddress);
    }

    @Transactional
    public CheckInResponse checkInManuallyByReception(String receptionistEmail, Long tokenId, String ipAddress) {
        User actor = requireActor(receptionistEmail);
        QueueToken token = tokenRepository.findById(tokenId)
                .orElseThrow(() -> new ResourceNotFoundException("Token not found."));
        return performCheckIn(token, CheckInMethod.RECEPTION_MANUAL, actor, ipAddress);
    }

    @Transactional
    public KioskCheckInResponse kioskCheckIn(QrCheckInRequest request, String ipAddress) {
        QueueToken token = resolveTokenFromQr(request.qrPayload());
        CheckIn checkIn = performCheckInInternal(token, CheckInMethod.KIOSK_QR, null, ipAddress);
        Doctor doctor = token.getDoctor();
        Department department = doctor.getDepartment();
        return new KioskCheckInResponse(
                token.getTokenNumber(),
                doctor.getUser().getFullName(),
                department.getName(),
                department.getBranch().getName(),
                department.getBranch().getHospital().getName(),
                token.getTokenDate(),
                token.getStatus(),
                checkIn.getCheckedInAt(),
                "Checked in successfully. Please wait until your token number is called.");
    }

    private QueueToken resolveTokenFromQr(String qrPayload) {
        Long tokenId = qrCodeService.parseAndVerify(qrPayload);
        return tokenRepository.findById(tokenId)
                .orElseThrow(() -> new ResourceNotFoundException("Token not found."));
    }

    private CheckInResponse performCheckIn(QueueToken token, CheckInMethod method, User actor, String ipAddress) {
        CheckIn checkIn = performCheckInInternal(token, method, actor, ipAddress);
        String message = method == CheckInMethod.RECEPTION_QR
                ? "Token " + token.getTokenNumber() + " verified and checked in."
                : "Token " + token.getTokenNumber() + " checked in manually.";
        return new CheckInResponse(
                checkIn.getId(),
                TokenResponse.from(token),
                checkIn.getMethod(),
                checkIn.getCheckedInAt(),
                actor == null ? null : actor.getFullName(),
                message);
    }

    private CheckIn performCheckInInternal(QueueToken token, CheckInMethod method, User actor, String ipAddress) {
        TokenStatus status = token.getStatus();
        if (status == TokenStatus.CHECKED_IN || status == TokenStatus.IN_CONSULTATION
                || status == TokenStatus.COMPLETED) {
            throw new DuplicateResourceException(ALREADY_CHECKED_IN_MESSAGE);
        }
        if (status == TokenStatus.CANCELLED) {
            throw new BadRequestException("This token has been cancelled and can no longer be checked in.");
        }
        if (status == TokenStatus.NO_SHOW || status == TokenStatus.SKIPPED) {
            throw new BadRequestException("This token is closed and can no longer be checked in.");
        }

        LocalDate today = LocalDate.now(clock);
        if (token.getTokenDate().isBefore(today)) {
            throw new BadRequestException("The check-in window for this token has passed.");
        }
        if (token.getTokenDate().isAfter(today)) {
            throw new BadRequestException("Check-in opens on "
                    + token.getTokenDate().format(CHECK_IN_DATE_FORMAT) + ".");
        }

        Doctor doctor = token.getDoctor();
        if (!doctor.isEnabled() || !isVisible(doctor.getDepartment())) {
            throw new BadRequestException("This doctor is not available for check-in today.");
        }

        Instant now = Instant.now(clock);
        CheckIn checkIn = new CheckIn();
        checkIn.setToken(token);
        checkIn.setAppointment(token.getAppointment());
        checkIn.setPatient(token.getPatient());
        checkIn.setDoctor(doctor);
        checkIn.setMethod(method);
        checkIn.setCheckedInBy(actor);
        checkIn.setCheckedInAt(now);
        try {
            // The unique constraint on check_ins.token_id is the final guard against a reused QR.
            checkIn = checkInRepository.saveAndFlush(checkIn);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException(ALREADY_CHECKED_IN_MESSAGE);
        }

        token.setStatus(TokenStatus.CHECKED_IN);
        token.setCheckedInAt(now);
        token = tokenRepository.saveAndFlush(token);

        Map<String, Object> details = new HashMap<>();
        details.put("tokenNumber", token.getTokenNumber());
        details.put("patientId", token.getPatient().getId());
        details.put("doctorId", doctor.getId());
        details.put("tokenDate", token.getTokenDate().toString());
        details.put("method", method.name());
        if (token.getAppointment() != null) {
            details.put("appointmentId", token.getAppointment().getId());
        }
        auditService.record(actor, "TOKEN_CHECKED_IN", "QUEUE_TOKEN", String.valueOf(token.getId()),
                details, ipAddress);
        queueService.publishQueueUpdate(doctor.getId(), token.getTokenDate());
        notificationService.tokenCheckedIn(token, method);

        return checkIn;
    }

    private User requireActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
    }

    private boolean isVisible(Department department) {
        return department.isEnabled() && department.getBranch().isEnabled()
                && department.getBranch().getHospital().isEnabled();
    }
}
