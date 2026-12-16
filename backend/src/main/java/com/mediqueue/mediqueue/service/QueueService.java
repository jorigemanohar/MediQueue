package com.mediqueue.mediqueue.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mediqueue.mediqueue.dto.DoctorQueueView;
import com.mediqueue.mediqueue.dto.KioskQueueDoctorResponse;
import com.mediqueue.mediqueue.dto.PatientQueueView;
import com.mediqueue.mediqueue.dto.QueueBoardItem;
import com.mediqueue.mediqueue.dto.QueueEntryView;
import com.mediqueue.mediqueue.dto.QueueEventView;
import com.mediqueue.mediqueue.dto.QueueLastEvent;
import com.mediqueue.mediqueue.dto.QueueSnapshot;
import com.mediqueue.mediqueue.dto.ReceptionQueueBoardResponse;
import com.mediqueue.mediqueue.entity.Appointment;
import com.mediqueue.mediqueue.entity.AppointmentStatus;
import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.QueueEvent;
import com.mediqueue.mediqueue.entity.QueueEventType;
import com.mediqueue.mediqueue.entity.QueueToken;
import com.mediqueue.mediqueue.entity.TokenStatus;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.BadRequestException;
import com.mediqueue.mediqueue.exception.ConflictException;
import com.mediqueue.mediqueue.exception.ResourceNotFoundException;
import com.mediqueue.mediqueue.repository.AppointmentRepository;
import com.mediqueue.mediqueue.repository.DoctorRepository;
import com.mediqueue.mediqueue.repository.PatientRepository;
import com.mediqueue.mediqueue.repository.QueueEventRepository;
import com.mediqueue.mediqueue.repository.QueueTokenRepository;
import com.mediqueue.mediqueue.repository.UserRepository;

/**
 * Live queue state machine for a doctor's day.
 *
 * <pre>
 * WAITING --check-in--> CHECKED_IN --call next--> CHECKED_IN (called)
 *   called --start consultation--> IN_CONSULTATION --complete--> COMPLETED
 *   called --skip--> SKIPPED
 *   called --recall--> CHECKED_IN (called, callCount+1)
 * </pre>
 *
 * Only today's queue can be changed. Every mutation locks the doctor row so the doctor portal and
 * reception cannot call/skip/start the same patient concurrently, writes an append-only
 * queue_events row plus an audit entry, and broadcasts a privacy-safe snapshot over WebSocket.
 */
@Service
public class QueueService {

    private static final int DEFAULT_CONSULTATION_MINUTES = 15;
    private static final int RECENTLY_CLOSED_LIMIT = 10;
    private static final int MAX_NOTE_LENGTH = 200;
    private static final String DEFAULT_SKIP_REASON = "Patient did not respond when called";
    private static final String DOCTOR_UNAVAILABLE = "This doctor is not available for live queue actions.";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH);
    private static final Set<TokenStatus> CLOSED_STATUSES = EnumSet.of(
            TokenStatus.COMPLETED, TokenStatus.SKIPPED, TokenStatus.NO_SHOW, TokenStatus.CANCELLED);

    private final QueueTokenRepository tokenRepository;
    private final QueueEventRepository eventRepository;
    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final QueueBroadcastService broadcastService;
    private final NotificationService notificationService;
    private final Clock clock;

    public QueueService(QueueTokenRepository tokenRepository,
                        QueueEventRepository eventRepository,
                        AppointmentRepository appointmentRepository,
                        DoctorRepository doctorRepository,
                        PatientRepository patientRepository,
                        UserRepository userRepository,
                        AuditService auditService,
                        QueueBroadcastService broadcastService,
                        NotificationService notificationService,
                        Clock clock) {
        this.tokenRepository = tokenRepository;
        this.eventRepository = eventRepository;
        this.appointmentRepository = appointmentRepository;
        this.doctorRepository = doctorRepository;
        this.patientRepository = patientRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.broadcastService = broadcastService;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    // ---- Broadcast hook (called by TokenService / CheckInService after token changes) ----

    @Transactional(readOnly = true)
    public void publishQueueUpdate(Long doctorId, LocalDate tokenDate) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found."));
        List<QueueToken> tokens = loadTokens(doctorId, tokenDate);
        QueueSnapshot snapshot = buildSnapshot(doctor, tokenDate, tokens, Instant.now(clock));
        broadcastService.publishAfterCommit(snapshot);
        notifyNextInLine(tokens);
    }

    // ---- Doctor portal ----

    @Transactional(readOnly = true)
    public DoctorQueueView getDoctorQueue(String email, LocalDate date) {
        User actor = requireActor(email);
        Doctor doctor = requireDoctorProfile(actor);
        LocalDate targetDate = date == null ? LocalDate.now(clock) : date;
        Instant now = Instant.now(clock);
        return buildDoctorQueueView(doctor, targetDate, loadTokens(doctor.getId(), targetDate), now);
    }

    @Transactional
    public DoctorQueueView callNextForDoctor(String email, String ipAddress) {
        User actor = requireActor(email);
        Doctor doctor = requireDoctorProfile(actor);
        return callNextInternal(doctor.getId(), actor, "DOCTOR", ipAddress);
    }

    @Transactional
    public DoctorQueueView recallForDoctor(String email, String ipAddress) {
        User actor = requireActor(email);
        Doctor doctor = requireDoctorProfile(actor);
        return recallInternal(doctor.getId(), actor, "DOCTOR", ipAddress);
    }

    @Transactional
    public DoctorQueueView skipForDoctor(String email, String reason, String ipAddress) {
        User actor = requireActor(email);
        Doctor doctor = requireDoctorProfile(actor);
        return skipInternal(doctor.getId(), reason, actor, "DOCTOR", ipAddress);
    }

    @Transactional
    public DoctorQueueView startConsultationForDoctor(String email, String ipAddress) {
        User actor = requireActor(email);
        Doctor doctor = requireDoctorProfile(actor);
        return startConsultationInternal(doctor.getId(), actor, "DOCTOR", ipAddress);
    }

    @Transactional
    public DoctorQueueView completeConsultationForDoctor(String email, String ipAddress) {
        User actor = requireActor(email);
        Doctor doctor = requireDoctorProfile(actor);
        return completeConsultationInternal(doctor.getId(), actor, "DOCTOR", ipAddress);
    }

    // ---- Reception ----

    @Transactional(readOnly = true)
    public ReceptionQueueBoardResponse getReceptionBoard(LocalDate date, Long doctorId) {
        LocalDate targetDate = date == null ? LocalDate.now(clock) : date;
        Instant now = Instant.now(clock);
        List<Doctor> doctors;
        if (doctorId != null) {
            doctors = List.of(doctorRepository.findById(doctorId)
                    .orElseThrow(() -> new ResourceNotFoundException("Doctor not found.")));
        } else {
            doctors = doctorRepository.findByEnabledTrueOrderByUserFullNameAsc().stream()
                    .filter(doctor -> isVisible(doctor.getDepartment()))
                    .toList();
        }
        List<DoctorQueueView> views = doctors.stream()
                .map(doctor -> buildDoctorQueueView(doctor, targetDate, loadTokens(doctor.getId(), targetDate), now))
                .toList();
        return new ReceptionQueueBoardResponse(targetDate, now, views);
    }

    @Transactional
    public DoctorQueueView callNextForReception(String email, Long doctorId, String ipAddress) {
        User actor = requireActor(email);
        return callNextInternal(doctorId, actor, "RECEPTIONIST", ipAddress);
    }

    @Transactional
    public DoctorQueueView recallForReception(String email, Long doctorId, String ipAddress) {
        User actor = requireActor(email);
        return recallInternal(doctorId, actor, "RECEPTIONIST", ipAddress);
    }

    @Transactional
    public DoctorQueueView skipForReception(String email, Long doctorId, String reason, String ipAddress) {
        User actor = requireActor(email);
        return skipInternal(doctorId, reason, actor, "RECEPTIONIST", ipAddress);
    }

    // ---- Patient ----

    @Transactional(readOnly = true)
    public PatientQueueView getPatientQueue(String email, Long tokenId) {
        Patient patient = requirePatient(email);
        QueueToken token = tokenRepository.findByIdAndPatientId(tokenId, patient.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Token not found."));
        Doctor doctor = token.getDoctor();
        LocalDate tokenDate = token.getTokenDate();
        Instant now = Instant.now(clock);
        List<QueueToken> tokens = loadTokens(doctor.getId(), tokenDate);
        QueueSnapshot snapshot = buildSnapshot(doctor, tokenDate, tokens, now);

        int averageMinutes = averageConsultationMinutes(doctor);
        TokenStatus status = token.getStatus();
        boolean inLiveQueue = false;
        Integer patientsAhead = null;
        Integer estimatedWaitMinutes = null;
        String positionLabel;

        if (status == TokenStatus.IN_CONSULTATION) {
            inLiveQueue = true;
            patientsAhead = 0;
            estimatedWaitMinutes = 0;
            positionLabel = "You are with the doctor now.";
        } else if (status == TokenStatus.CHECKED_IN) {
            inLiveQueue = true;
            if (token.getCalledAt() != null) {
                patientsAhead = 0;
                estimatedWaitMinutes = 0;
                positionLabel = "Your token has been called. Please proceed to the doctor's room.";
            } else {
                long ahead = inConsultationOf(tokens).isPresent() ? 1 : 0;
                if (calledOf(tokens).isPresent()) {
                    ahead++;
                }
                ahead += waitingOf(tokens).stream()
                        .filter(other -> other.getSequenceNumber() < token.getSequenceNumber())
                        .count();
                patientsAhead = (int) ahead;
                estimatedWaitMinutes = (int) ahead * averageMinutes;
                positionLabel = ahead == 0
                        ? "You are next in line."
                        : ahead == 1
                                ? "1 patient ahead of you."
                                : ahead + " patients ahead of you.";
            }
        } else if (status == TokenStatus.WAITING) {
            LocalDate today = LocalDate.now(clock);
            if (tokenDate.isBefore(today)) {
                positionLabel = "This token's date has passed and it was not checked in.";
            } else if (tokenDate.isAfter(today)) {
                positionLabel = "Live queue tracking opens on " + tokenDate.format(DATE_FORMAT)
                        + ". Check in on that day to join the queue.";
            } else {
                positionLabel = "Not checked in yet. Check in at reception or the kiosk to join the live queue.";
            }
        } else {
            positionLabel = switch (status) {
                case COMPLETED -> "Consultation completed.";
                case CANCELLED -> "This token was cancelled.";
                case NO_SHOW -> "This token was marked no-show.";
                case SKIPPED -> "This token was skipped.";
                default -> "This token is closed.";
            };
        }

        return new PatientQueueView(
                token.getId(),
                token.getTokenNumber(),
                token.getSequenceNumber(),
                status,
                token.getSource(),
                tokenDate,
                doctor.getId(),
                doctor.getUser().getFullName(),
                doctor.getSpecialization(),
                doctor.getDepartment().getName(),
                doctor.getDepartment().getBranch().getName(),
                doctor.getDepartment().getBranch().getHospital().getName(),
                inLiveQueue,
                patientsAhead,
                estimatedWaitMinutes,
                averageMinutes,
                positionLabel,
                snapshot);
    }

    // ---- Public kiosk / queue display ----

    @Transactional(readOnly = true)
    public List<KioskQueueDoctorResponse> listKioskDoctors() {
        return doctorRepository.findByEnabledTrueOrderByUserFullNameAsc().stream()
                .filter(doctor -> isVisible(doctor.getDepartment()))
                .map(KioskQueueDoctorResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public QueueSnapshot getKioskQueue(Long doctorId, LocalDate date) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .filter(Doctor::isEnabled)
                .filter(d -> isVisible(d.getDepartment()))
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found."));
        LocalDate targetDate = date == null ? LocalDate.now(clock) : date;
        return buildSnapshot(doctor, targetDate, loadTokens(doctor.getId(), targetDate), Instant.now(clock));
    }

    // ---- Queue actions (shared by doctor and reception) ----

    private DoctorQueueView callNextInternal(Long doctorId, User actor, String actorRole, String ipAddress) {
        Doctor doctor = lockAvailableDoctor(doctorId);
        LocalDate today = LocalDate.now(clock);
        Instant now = Instant.now(clock);
        List<QueueToken> tokens = loadTokens(doctor.getId(), today);

        Optional<QueueToken> inConsultation = inConsultationOf(tokens);
        if (inConsultation.isPresent()) {
            throw new ConflictException("Complete the current consultation for token "
                    + inConsultation.get().getTokenNumber() + " before calling the next patient.");
        }
        Optional<QueueToken> called = calledOf(tokens);
        if (called.isPresent()) {
            throw new ConflictException("Token " + called.get().getTokenNumber()
                    + " is already called. Start the consultation, recall or skip it first.");
        }
        QueueToken next = waitingOf(tokens).stream().findFirst()
                .orElseThrow(() -> new BadRequestException("There are no checked-in patients waiting in the queue."));

        next.setCalledAt(now);
        next.setCallCount(next.getCallCount() + 1);
        tokenRepository.saveAndFlush(next);

        recordEvent(doctor, next, QueueEventType.TOKEN_CALLED, TokenStatus.CHECKED_IN, TokenStatus.CHECKED_IN,
                null, actor, actorRole);
        auditQueue(actor, "QUEUE_TOKEN_CALLED", next, doctor, Map.of("callCount", next.getCallCount()), ipAddress);
        notificationService.queueTokenCalled(next);

        return finishAction(doctor, today, tokens, now);
    }

    private DoctorQueueView recallInternal(Long doctorId, User actor, String actorRole, String ipAddress) {
        Doctor doctor = lockAvailableDoctor(doctorId);
        LocalDate today = LocalDate.now(clock);
        Instant now = Instant.now(clock);
        List<QueueToken> tokens = loadTokens(doctor.getId(), today);

        QueueToken called = calledOf(tokens)
                .orElseThrow(() -> new BadRequestException("No patient is currently called. Call the next patient first."));

        called.setCalledAt(now);
        called.setCallCount(called.getCallCount() + 1);
        tokenRepository.saveAndFlush(called);

        recordEvent(doctor, called, QueueEventType.TOKEN_RECALLED, TokenStatus.CHECKED_IN, TokenStatus.CHECKED_IN,
                "Recall #" + called.getCallCount(), actor, actorRole);
        auditQueue(actor, "QUEUE_TOKEN_RECALLED", called, doctor, Map.of("callCount", called.getCallCount()), ipAddress);
        notificationService.queueTokenRecalled(called);

        return finishAction(doctor, today, tokens, now);
    }

    private DoctorQueueView skipInternal(Long doctorId, String reason, User actor, String actorRole, String ipAddress) {
        Doctor doctor = lockAvailableDoctor(doctorId);
        LocalDate today = LocalDate.now(clock);
        Instant now = Instant.now(clock);
        List<QueueToken> tokens = loadTokens(doctor.getId(), today);

        QueueToken called = calledOf(tokens)
                .orElseThrow(() -> new BadRequestException("No patient is currently called. Call the next patient first."));

        String normalizedReason = reason == null || reason.isBlank()
                ? DEFAULT_SKIP_REASON
                : truncate(reason.trim(), MAX_NOTE_LENGTH);
        called.setStatus(TokenStatus.SKIPPED);
        called.setClosedAt(now);
        called.setCloseReason(normalizedReason);
        tokenRepository.saveAndFlush(called);

        recordEvent(doctor, called, QueueEventType.TOKEN_SKIPPED, TokenStatus.CHECKED_IN, TokenStatus.SKIPPED,
                normalizedReason, actor, actorRole);
        auditQueue(actor, "QUEUE_TOKEN_SKIPPED", called, doctor, Map.of("reason", normalizedReason), ipAddress);
        notificationService.queueTokenSkipped(called, normalizedReason);

        return finishAction(doctor, today, tokens, now);
    }

    private DoctorQueueView startConsultationInternal(Long doctorId, User actor, String actorRole, String ipAddress) {
        Doctor doctor = lockAvailableDoctor(doctorId);
        LocalDate today = LocalDate.now(clock);
        Instant now = Instant.now(clock);
        List<QueueToken> tokens = loadTokens(doctor.getId(), today);

        Optional<QueueToken> inConsultation = inConsultationOf(tokens);
        if (inConsultation.isPresent()) {
            throw new ConflictException("A consultation is already in progress for token "
                    + inConsultation.get().getTokenNumber() + ".");
        }
        QueueToken called = calledOf(tokens)
                .orElseThrow(() -> new BadRequestException("Call a patient before starting the consultation."));

        called.setStatus(TokenStatus.IN_CONSULTATION);
        called.setConsultationStartedAt(now);
        tokenRepository.saveAndFlush(called);

        recordEvent(doctor, called, QueueEventType.CONSULTATION_STARTED, TokenStatus.CHECKED_IN,
                TokenStatus.IN_CONSULTATION, null, actor, actorRole);
        auditQueue(actor, "CONSULTATION_STARTED", called, doctor, Map.of(), ipAddress);
        notificationService.consultationStarted(called);

        return finishAction(doctor, today, tokens, now);
    }

    private DoctorQueueView completeConsultationInternal(Long doctorId, User actor, String actorRole, String ipAddress) {
        Doctor doctor = lockAvailableDoctor(doctorId);
        LocalDate today = LocalDate.now(clock);
        Instant now = Instant.now(clock);
        List<QueueToken> tokens = loadTokens(doctor.getId(), today);

        QueueToken inConsultation = inConsultationOf(tokens)
                .orElseThrow(() -> new BadRequestException("No consultation is currently in progress."));

        inConsultation.setStatus(TokenStatus.COMPLETED);
        inConsultation.setConsultationCompletedAt(now);
        inConsultation.setClosedAt(now);
        inConsultation.setCloseReason("Consultation completed");
        tokenRepository.saveAndFlush(inConsultation);

        Map<String, Object> auditExtra = new HashMap<>();
        if (inConsultation.getConsultationStartedAt() != null) {
            long seconds = Math.max(0, now.getEpochSecond() - inConsultation.getConsultationStartedAt().getEpochSecond());
            auditExtra.put("durationSeconds", seconds);
        }
        recordEvent(doctor, inConsultation, QueueEventType.CONSULTATION_COMPLETED, TokenStatus.IN_CONSULTATION,
                TokenStatus.COMPLETED, null, actor, actorRole);
        auditQueue(actor, "CONSULTATION_COMPLETED", inConsultation, doctor, auditExtra, ipAddress);
        notificationService.consultationCompleted(inConsultation);

        Appointment appointment = inConsultation.getAppointment();
        if (appointment != null && appointment.getStatus() == AppointmentStatus.BOOKED) {
            appointment.setStatus(AppointmentStatus.COMPLETED);
            appointmentRepository.saveAndFlush(appointment);
            Map<String, Object> details = new HashMap<>();
            details.put("patientId", appointment.getPatient().getId());
            details.put("doctorId", appointment.getDoctor().getId());
            details.put("appointmentDate", appointment.getAppointmentDate().toString());
            details.put("startTime", appointment.getStartTime().toString());
            details.put("markedBy", actorRole);
            auditService.record(actor, "APPOINTMENT_COMPLETED", "APPOINTMENT", String.valueOf(appointment.getId()),
                    details, ipAddress);
        }

        return finishAction(doctor, today, tokens, now);
    }

    private DoctorQueueView finishAction(Doctor doctor, LocalDate today, List<QueueToken> tokens, Instant now) {
        DoctorQueueView view = buildDoctorQueueView(doctor, today, tokens, now);
        broadcastService.publishAfterCommit(view.snapshot());
        notifyNextInLine(tokens);
        return view;
    }

    /** Alerts the first checked-in patient waiting in this doctor's queue that they are next. */
    private void notifyNextInLine(List<QueueToken> tokens) {
        waitingOf(tokens).stream().findFirst()
                .ifPresent(token -> notificationService.nextInLine(token));
    }

    // ---- View assembly ----

    private QueueSnapshot buildSnapshot(Doctor doctor, LocalDate date, List<QueueToken> tokens, Instant now) {
        Optional<QueueToken> inConsultation = inConsultationOf(tokens);
        Optional<QueueToken> called = calledOf(tokens);
        List<QueueToken> waiting = waitingOf(tokens);

        List<QueueBoardItem> queue = new ArrayList<>();
        called.ifPresent(token -> queue.add(QueueBoardItem.from(token)));
        waiting.forEach(token -> queue.add(QueueBoardItem.from(token)));

        int notCheckedIn = countStatus(tokens, TokenStatus.WAITING);
        int checkedIn = countStatus(tokens, TokenStatus.CHECKED_IN);
        QueueSnapshot.Counts counts = new QueueSnapshot.Counts(
                notCheckedIn,
                checkedIn,
                waiting.size(),
                called.isPresent() ? 1 : 0,
                inConsultation.isPresent() ? 1 : 0,
                countStatus(tokens, TokenStatus.COMPLETED),
                countStatus(tokens, TokenStatus.SKIPPED),
                countStatus(tokens, TokenStatus.CANCELLED),
                countStatus(tokens, TokenStatus.NO_SHOW),
                tokens.size());

        QueueLastEvent lastEvent = eventRepository
                .findTopByDoctorIdAndTokenDateOrderByCreatedAtDescIdDesc(doctor.getId(), date)
                .map(QueueLastEvent::from)
                .orElse(null);

        Department department = doctor.getDepartment();
        return new QueueSnapshot(
                QueueSnapshot.EVENT_TYPE,
                doctor.getId(),
                doctor.getUser().getFullName(),
                doctor.getSpecialization(),
                department.getName(),
                department.getBranch().getName(),
                department.getBranch().getHospital().getName(),
                date,
                now,
                inConsultation.map(QueueBoardItem::from).orElse(null),
                called.map(QueueBoardItem::from).orElse(null),
                List.copyOf(queue),
                counts,
                lastEvent);
    }

    private DoctorQueueView buildDoctorQueueView(Doctor doctor, LocalDate date, List<QueueToken> tokens, Instant now) {
        Optional<QueueToken> inConsultation = inConsultationOf(tokens);
        Optional<QueueToken> called = calledOf(tokens);
        List<QueueToken> waiting = waitingOf(tokens);
        boolean actionable = date.equals(LocalDate.now(clock));

        List<QueueEntryView> recentlyClosed = tokens.stream()
                .filter(token -> CLOSED_STATUSES.contains(token.getStatus()))
                .sorted(Comparator
                        .comparing(QueueToken::getClosedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(QueueToken::getSequenceNumber, Comparator.reverseOrder()))
                .limit(RECENTLY_CLOSED_LIMIT)
                .map(QueueEntryView::from)
                .toList();

        List<QueueEventView> recentEvents = eventRepository
                .findTop20ByDoctorIdAndTokenDateOrderByCreatedAtDescIdDesc(doctor.getId(), date).stream()
                .map(QueueEventView::from)
                .toList();

        boolean hasInConsultation = inConsultation.isPresent();
        boolean hasCalled = called.isPresent();

        Department department = doctor.getDepartment();
        return new DoctorQueueView(
                doctor.getId(),
                doctor.getUser().getFullName(),
                doctor.getSpecialization(),
                department.getName(),
                department.getBranch().getName(),
                department.getBranch().getHospital().getName(),
                averageConsultationMinutes(doctor),
                date,
                now,
                buildSnapshot(doctor, date, tokens, now),
                inConsultation.map(QueueEntryView::from).orElse(null),
                called.map(QueueEntryView::from).orElse(null),
                waiting.stream().map(QueueEntryView::from).toList(),
                tokens.stream().filter(token -> token.getStatus() == TokenStatus.WAITING)
                        .map(QueueEntryView::from).toList(),
                recentlyClosed,
                recentEvents,
                actionable && !hasInConsultation && !hasCalled && !waiting.isEmpty(),
                actionable && hasCalled,
                actionable && hasCalled,
                actionable && hasCalled && !hasInConsultation,
                actionable && hasInConsultation);
    }

    // ---- Shared helpers ----

    private List<QueueToken> loadTokens(Long doctorId, LocalDate tokenDate) {
        return tokenRepository.findByDoctorIdAndTokenDateOrderBySequenceNumberAsc(doctorId, tokenDate);
    }

    private List<QueueToken> waitingOf(List<QueueToken> tokens) {
        return tokens.stream()
                .filter(token -> token.getStatus() == TokenStatus.CHECKED_IN && token.getCalledAt() == null)
                .toList();
    }

    private Optional<QueueToken> calledOf(List<QueueToken> tokens) {
        return tokens.stream()
                .filter(token -> token.getStatus() == TokenStatus.CHECKED_IN && token.getCalledAt() != null)
                .max(Comparator.comparing(QueueToken::getCalledAt)
                        .thenComparingInt(QueueToken::getSequenceNumber));
    }

    private Optional<QueueToken> inConsultationOf(List<QueueToken> tokens) {
        return tokens.stream()
                .filter(token -> token.getStatus() == TokenStatus.IN_CONSULTATION)
                .max(Comparator
                        .comparing((QueueToken token) -> token.getConsultationStartedAt() == null
                                ? Instant.EPOCH : token.getConsultationStartedAt())
                        .thenComparingInt(QueueToken::getSequenceNumber));
    }

    private int countStatus(List<QueueToken> tokens, TokenStatus status) {
        return (int) tokens.stream().filter(token -> token.getStatus() == status).count();
    }

    private int averageConsultationMinutes(Doctor doctor) {
        return doctor.getConsultationDurationMinutes() > 0
                ? doctor.getConsultationDurationMinutes()
                : DEFAULT_CONSULTATION_MINUTES;
    }

    private void recordEvent(Doctor doctor, QueueToken token, QueueEventType type, TokenStatus from, TokenStatus to,
                             String note, User actor, String actorRole) {
        QueueEvent event = new QueueEvent();
        event.setDoctor(doctor);
        event.setToken(token);
        event.setPatient(token.getPatient());
        event.setTokenDate(token.getTokenDate());
        event.setEventType(type);
        event.setTokenNumber(token.getTokenNumber());
        event.setSequenceNumber(token.getSequenceNumber());
        event.setActor(actor);
        event.setActorRole(actorRole);
        event.setFromStatus(from);
        event.setToStatus(to);
        event.setNote(note == null ? null : truncate(note, 300));
        eventRepository.saveAndFlush(event);
    }

    private void auditQueue(User actor, String action, QueueToken token, Doctor doctor,
                            Map<String, Object> extra, String ipAddress) {
        Map<String, Object> details = new HashMap<>();
        details.put("tokenNumber", token.getTokenNumber());
        details.put("patientId", token.getPatient().getId());
        details.put("doctorId", doctor.getId());
        details.put("tokenDate", token.getTokenDate().toString());
        details.putAll(extra);
        if (token.getAppointment() != null) {
            details.putIfAbsent("appointmentId", token.getAppointment().getId());
        }
        auditService.record(actor, action, "QUEUE_TOKEN", String.valueOf(token.getId()), details, ipAddress);
    }

    private Doctor lockAvailableDoctor(Long doctorId) {
        Doctor doctor = doctorRepository.findByIdForUpdate(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found."));
        if (!doctor.isEnabled() || !isVisible(doctor.getDepartment())) {
            throw new BadRequestException(DOCTOR_UNAVAILABLE);
        }
        return doctor;
    }

    private User requireActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
    }

    private Doctor requireDoctorProfile(User actor) {
        return doctorRepository.findByUserId(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found."));
    }

    private Patient requirePatient(String email) {
        User user = requireActor(email);
        return patientRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found."));
    }

    private boolean isVisible(Department department) {
        return department.isEnabled() && department.getBranch().isEnabled()
                && department.getBranch().getHospital().isEnabled();
    }

    private String truncate(String value, int maxLength) {
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
