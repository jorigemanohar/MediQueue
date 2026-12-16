package com.mediqueue.mediqueue.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mediqueue.mediqueue.dto.PatientServiceTokenView;
import com.mediqueue.mediqueue.dto.ServiceBoardItem;
import com.mediqueue.mediqueue.dto.ServiceOrderContextResponse;
import com.mediqueue.mediqueue.dto.ServiceOrderPatientOption;
import com.mediqueue.mediqueue.dto.ServiceOrderRequest;
import com.mediqueue.mediqueue.dto.ServiceQueueBoardResponse;
import com.mediqueue.mediqueue.dto.ServiceQueueOptionResponse;
import com.mediqueue.mediqueue.dto.ServiceQueueSnapshot;
import com.mediqueue.mediqueue.dto.ServiceQueueSummary;
import com.mediqueue.mediqueue.dto.ServiceQueueView;
import com.mediqueue.mediqueue.dto.ServiceTokenEntryView;
import com.mediqueue.mediqueue.entity.Appointment;
import com.mediqueue.mediqueue.entity.Branch;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.ServiceQueue;
import com.mediqueue.mediqueue.entity.ServiceToken;
import com.mediqueue.mediqueue.entity.ServiceTokenStatus;
import com.mediqueue.mediqueue.entity.ServiceType;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.BadRequestException;
import com.mediqueue.mediqueue.exception.ConflictException;
import com.mediqueue.mediqueue.exception.DuplicateResourceException;
import com.mediqueue.mediqueue.exception.ResourceNotFoundException;
import com.mediqueue.mediqueue.repository.AppointmentRepository;
import com.mediqueue.mediqueue.repository.DoctorRepository;
import com.mediqueue.mediqueue.repository.PatientRepository;
import com.mediqueue.mediqueue.repository.ServiceQueueRepository;
import com.mediqueue.mediqueue.repository.ServiceTokenRepository;
import com.mediqueue.mediqueue.repository.UserRepository;

/**
 * Laboratory and pharmacy service queue state machine.
 *
 * <pre>
 * WAITING --call next--> CALLED --start service--> IN_SERVICE --complete--> COMPLETED
 *    CALLED --recall--> CALLED (callCount+1)
 *    CALLED --skip--> SKIPPED
 *    WAITING/CALLED --cancel--> CANCELLED
 * </pre>
 *
 * Only today's queue can be changed. Every staff mutation locks the service queue row so two
 * counters cannot call the same patient concurrently, writes an audit entry, notifies the patient
 * in the same transaction and broadcasts a privacy-safe snapshot over WebSocket.
 */
@Service
public class ServiceQueueService {

    private static final int RECENTLY_CLOSED_LIMIT = 10;
    private static final int MAX_REASON_LENGTH = 200;
    private static final String DEFAULT_SKIP_REASON = "Patient did not respond when called";
    private static final String DEFAULT_CANCEL_REASON = "Cancelled at the counter";
    private static final String QUEUE_UNAVAILABLE = "This service queue is not available for live queue actions.";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH);

    private final ServiceQueueRepository queueRepository;
    private final ServiceTokenRepository tokenRepository;
    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final ServiceQueueBroadcastService broadcastService;
    private final NotificationService notificationService;
    private final Clock clock;

    public ServiceQueueService(ServiceQueueRepository queueRepository,
                               ServiceTokenRepository tokenRepository,
                               AppointmentRepository appointmentRepository,
                               DoctorRepository doctorRepository,
                               PatientRepository patientRepository,
                               UserRepository userRepository,
                               AuditService auditService,
                               ServiceQueueBroadcastService broadcastService,
                               NotificationService notificationService,
                               Clock clock) {
        this.queueRepository = queueRepository;
        this.tokenRepository = tokenRepository;
        this.appointmentRepository = appointmentRepository;
        this.doctorRepository = doctorRepository;
        this.patientRepository = patientRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.broadcastService = broadcastService;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    // ---- Broadcast hook ----

    @Transactional(readOnly = true)
    public void publishQueueUpdate(Long queueId, LocalDate tokenDate) {
        ServiceQueue queue = queueRepository.findWithBranchById(queueId)
                .orElseThrow(() -> new ResourceNotFoundException("Service queue not found."));
        List<ServiceToken> tokens = loadTokens(queueId, tokenDate);
        broadcastService.publishAfterCommit(buildSnapshot(queue, tokenDate, tokens, Instant.now(clock)));
    }

    // ---- Doctor portal: raise service orders ----

    @Transactional(readOnly = true)
    public ServiceOrderContextResponse getDoctorContext(String email) {
        User actor = requireActor(email);
        Doctor doctor = requireDoctorProfile(actor);
        Branch branch = doctor.getDepartment().getBranch();
        Map<Long, ServiceOrderPatientOption> patientsById = new LinkedHashMap<>();
        List<Appointment> appointments =
                appointmentRepository.findByDoctorIdOrderByAppointmentDateDescStartTimeDescIdDesc(doctor.getId());
        for (Appointment appointment : appointments) {
            Patient patient = appointment.getPatient();
            patientsById.putIfAbsent(patient.getId(), new ServiceOrderPatientOption(
                    patient.getId(),
                    patient.getUser().getFullName(),
                    patient.getUser().getPhone(),
                    appointment.getAppointmentDate(),
                    appointment.getStatus().name()));
        }
        return new ServiceOrderContextResponse(
                doctor.getUser().getFullName(),
                doctor.getDepartment().getName(),
                branch.getName(),
                branch.getHospital().getName(),
                pickBranchQueue(branch, ServiceType.LABORATORY).map(ServiceQueueOptionResponse::from).orElse(null),
                pickBranchQueue(branch, ServiceType.PHARMACY).map(ServiceQueueOptionResponse::from).orElse(null),
                List.copyOf(patientsById.values()));
    }

    @Transactional(readOnly = true)
    public List<ServiceTokenEntryView> listDoctorOrders(String email) {
        User actor = requireActor(email);
        Doctor doctor = requireDoctorProfile(actor);
        return tokenRepository.findByDoctorIdOrderByCreatedAtDescIdDesc(doctor.getId()).stream()
                .map(ServiceTokenEntryView::from)
                .toList();
    }

    @Transactional
    public ServiceTokenEntryView createServiceOrder(String email, ServiceOrderRequest request, String ipAddress) {
        User actor = requireActor(email);
        Doctor doctor = requireDoctorProfile(actor);
        Patient patient = patientRepository.findById(request.patientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found."));
        if (!patient.getUser().isEnabled()) {
            throw new BadRequestException("This patient account is disabled and cannot receive service tokens.");
        }
        Appointment appointment = appointmentRepository
                .findFirstByDoctorIdAndPatientIdOrderByAppointmentDateDescStartTimeDescIdDesc(
                        doctor.getId(), patient.getId())
                .orElseThrow(() -> new BadRequestException(
                        "You can only create service orders for patients who have an appointment with you."));

        Branch branch = doctor.getDepartment().getBranch();
        ServiceType serviceType = request.serviceType();
        ServiceQueue option = pickBranchQueue(branch, serviceType)
                .orElseThrow(() -> new BadRequestException(
                        "No " + serviceType.label().toLowerCase(Locale.ROOT) + " service queue is available at "
                                + branch.getName() + "."));
        ServiceQueue queue = lockAvailableQueue(option.getId());

        LocalDate today = LocalDate.now(clock);
        Instant now = Instant.now(clock);
        String serviceName = truncate(request.serviceName(), 160);
        String notes = request.notes() == null || request.notes().isBlank() ? null : truncate(request.notes(), 500);
        int nextSequence = tokenRepository
                .findTopByQueueIdAndTokenDateOrderBySequenceNumberDesc(queue.getId(), today)
                .map(last -> last.getSequenceNumber() + 1)
                .orElse(1);

        ServiceToken token = new ServiceToken();
        token.setQueue(queue);
        token.setTokenDate(today);
        token.setSequenceNumber(nextSequence);
        token.setTokenNumber(String.format("%s-%03d", serviceType.tokenPrefix(), nextSequence));
        token.setPatient(patient);
        token.setAppointment(appointment);
        token.setDoctor(doctor);
        token.setServiceName(serviceName);
        token.setNotes(notes);
        token.setStatus(ServiceTokenStatus.WAITING);
        token.setIssuedBy(actor);
        try {
            tokenRepository.saveAndFlush(token);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("A service token number conflict occurred. Please try again.");
        }

        Map<String, Object> extra = new HashMap<>();
        extra.put("serviceName", serviceName);
        extra.put("doctorId", doctor.getId());
        extra.put("appointmentId", appointment.getId());
        auditAction(actor, "SERVICE_TOKEN_ISSUED", token, extra, ipAddress);
        notificationService.serviceTokenIssued(token);
        broadcastService.publishAfterCommit(buildSnapshot(queue, today, loadTokens(queue.getId(), today), now));
        return ServiceTokenEntryView.from(token);
    }

    // ---- Patient portal: my service tokens ----

    @Transactional(readOnly = true)
    public List<PatientServiceTokenView> listPatientServiceTokens(String email) {
        Patient patient = requirePatient(email);
        LocalDate today = LocalDate.now(clock);
        Map<String, List<ServiceToken>> dayCache = new HashMap<>();
        List<PatientServiceTokenView> views = new ArrayList<>();
        for (ServiceToken token : tokenRepository.findByPatientIdOrderByCreatedAtDescIdDesc(patient.getId())) {
            String key = token.getTokenDate() + ":" + token.getQueue().getId();
            List<ServiceToken> dayTokens = dayCache.computeIfAbsent(key,
                    ignored -> loadTokens(token.getQueue().getId(), token.getTokenDate()));
            views.add(buildPatientView(token, dayTokens, today));
        }
        return views;
    }

    private PatientServiceTokenView buildPatientView(ServiceToken token, List<ServiceToken> dayTokens, LocalDate today) {
        ServiceQueue queue = token.getQueue();
        int avgMinutes = averageServiceMinutes(queue);
        ServiceTokenStatus status = token.getStatus();
        boolean activeInQueue = false;
        Integer patientsAhead = null;
        Integer estimatedWaitMinutes = null;
        String positionLabel;

        if (status == ServiceTokenStatus.IN_SERVICE) {
            activeInQueue = true;
            patientsAhead = 0;
            estimatedWaitMinutes = 0;
            positionLabel = "Your token is being served at the counter now.";
        } else if (status == ServiceTokenStatus.CALLED) {
            activeInQueue = true;
            patientsAhead = 0;
            estimatedWaitMinutes = 0;
            positionLabel = "Your token has been called. Please proceed to the counter.";
        } else if (status == ServiceTokenStatus.WAITING) {
            if (token.getTokenDate().isBefore(today)) {
                positionLabel = "This token's date has passed and the service was not completed.";
            } else if (token.getTokenDate().isAfter(today)) {
                positionLabel = "This service token is scheduled for "
                        + token.getTokenDate().format(DATE_FORMAT) + ".";
            } else {
                activeInQueue = true;
                int ahead = (calledOf(dayTokens).isPresent() ? 1 : 0)
                        + (inServiceOf(dayTokens).isPresent() ? 1 : 0)
                        + (int) waitingOf(dayTokens).stream()
                                .filter(other -> other.getSequenceNumber() < token.getSequenceNumber())
                                .count();
                patientsAhead = ahead;
                estimatedWaitMinutes = ahead * avgMinutes;
                if (ahead == 0) {
                    positionLabel = "You are next in line.";
                } else if (ahead == 1) {
                    positionLabel = "1 patient ahead of you.";
                } else {
                    positionLabel = ahead + " patients ahead of you.";
                }
            }
        } else if (status == ServiceTokenStatus.COMPLETED) {
            positionLabel = "Service completed.";
        } else if (status == ServiceTokenStatus.SKIPPED) {
            positionLabel = "This token was skipped.";
        } else if (status == ServiceTokenStatus.CANCELLED) {
            positionLabel = "This token was cancelled.";
        } else {
            positionLabel = "This token is closed.";
        }

        Doctor doctor = token.getDoctor();
        return new PatientServiceTokenView(
                token.getId(),
                token.getTokenNumber(),
                token.getSequenceNumber(),
                status,
                queue.getId(),
                queue.getName(),
                queue.getCode(),
                queue.getServiceType(),
                queue.getBranch().getName(),
                queue.getBranch().getHospital().getName(),
                token.getServiceName(),
                token.getNotes(),
                doctor == null || doctor.getUser() == null ? null : doctor.getUser().getFullName(),
                token.getTokenDate(),
                activeInQueue,
                patientsAhead,
                estimatedWaitMinutes,
                avgMinutes,
                positionLabel,
                token.getCalledAt(),
                token.getCallCount(),
                token.getServiceStartedAt(),
                token.getCompletedAt(),
                token.getClosedAt(),
                token.getCloseReason(),
                token.getCreatedAt());
    }

    // ---- Staff console ----

    @Transactional(readOnly = true)
    public ServiceQueueBoardResponse getStaffBoard(ServiceType serviceType, LocalDate date) {
        LocalDate targetDate = date == null ? LocalDate.now(clock) : date;
        List<ServiceQueueSummary> summaries = queueRepository.findEnabledByType(serviceType).stream()
                .filter(this::isVisible)
                .map(queue -> toSummary(queue, targetDate, loadTokens(queue.getId(), targetDate)))
                .toList();
        return new ServiceQueueBoardResponse(targetDate, Instant.now(clock), summaries);
    }

    @Transactional(readOnly = true)
    public ServiceQueueView getStaffQueueView(ServiceType serviceType, Long queueId, LocalDate date) {
        LocalDate targetDate = date == null ? LocalDate.now(clock) : date;
        ServiceQueue queue = queueRepository.findWithBranchById(queueId)
                .filter(found -> found.getServiceType() == serviceType)
                .orElseThrow(() -> new ResourceNotFoundException("Service queue not found."));
        return buildView(queue, targetDate, loadTokens(queue.getId(), targetDate), Instant.now(clock));
    }

    @Transactional
    public ServiceQueueView callNext(ServiceType serviceType, Long queueId, String email, String ipAddress) {
        User actor = requireActor(email);
        ServiceQueue queue = lockAvailableQueue(serviceType, queueId);
        LocalDate today = LocalDate.now(clock);
        Instant now = Instant.now(clock);
        List<ServiceToken> tokens = loadTokens(queue.getId(), today);

        Optional<ServiceToken> inService = inServiceOf(tokens);
        if (inService.isPresent()) {
            throw new ConflictException("Complete the current service for token "
                    + inService.get().getTokenNumber() + " before calling the next patient.");
        }
        Optional<ServiceToken> called = calledOf(tokens);
        if (called.isPresent()) {
            throw new ConflictException("Token " + called.get().getTokenNumber()
                    + " is already called. Start the service, recall or skip it first.");
        }
        ServiceToken next = waitingOf(tokens).stream().findFirst()
                .orElseThrow(() -> new BadRequestException("There are no patients waiting in this queue."));

        next.setStatus(ServiceTokenStatus.CALLED);
        next.setCalledAt(now);
        next.setCallCount(next.getCallCount() + 1);
        tokenRepository.saveAndFlush(next);
        Map<String, Object> extra = new HashMap<>();
        extra.put("callCount", next.getCallCount());
        auditAction(actor, "SERVICE_TOKEN_CALLED", next, extra, ipAddress);
        notificationService.serviceTokenCalled(next);
        return finishAction(queue, today, tokens, now);
    }

    @Transactional
    public ServiceQueueView recall(ServiceType serviceType, Long queueId, String email, String ipAddress) {
        User actor = requireActor(email);
        ServiceQueue queue = lockAvailableQueue(serviceType, queueId);
        LocalDate today = LocalDate.now(clock);
        Instant now = Instant.now(clock);
        List<ServiceToken> tokens = loadTokens(queue.getId(), today);

        ServiceToken called = calledOf(tokens)
                .orElseThrow(() -> new BadRequestException("No patient is currently called. Call the next patient first."));
        called.setCalledAt(now);
        called.setCallCount(called.getCallCount() + 1);
        tokenRepository.saveAndFlush(called);
        Map<String, Object> extra = new HashMap<>();
        extra.put("callCount", called.getCallCount());
        auditAction(actor, "SERVICE_TOKEN_RECALLED", called, extra, ipAddress);
        notificationService.serviceTokenRecalled(called);
        return finishAction(queue, today, tokens, now);
    }

    @Transactional
    public ServiceQueueView skip(ServiceType serviceType, Long queueId, String reason, String email, String ipAddress) {
        User actor = requireActor(email);
        ServiceQueue queue = lockAvailableQueue(serviceType, queueId);
        LocalDate today = LocalDate.now(clock);
        Instant now = Instant.now(clock);
        List<ServiceToken> tokens = loadTokens(queue.getId(), today);

        ServiceToken called = calledOf(tokens)
                .orElseThrow(() -> new BadRequestException("No patient is currently called. Call the next patient first."));
        String normalizedReason = reason == null || reason.isBlank() ? DEFAULT_SKIP_REASON : truncate(reason, MAX_REASON_LENGTH);
        called.setStatus(ServiceTokenStatus.SKIPPED);
        called.setClosedAt(now);
        called.setCloseReason(normalizedReason);
        tokenRepository.saveAndFlush(called);
        Map<String, Object> extra = new HashMap<>();
        extra.put("reason", normalizedReason);
        auditAction(actor, "SERVICE_TOKEN_SKIPPED", called, extra, ipAddress);
        notificationService.serviceTokenSkipped(called, normalizedReason);
        return finishAction(queue, today, tokens, now);
    }

    @Transactional
    public ServiceQueueView startService(ServiceType serviceType, Long queueId, String email, String ipAddress) {
        User actor = requireActor(email);
        ServiceQueue queue = lockAvailableQueue(serviceType, queueId);
        LocalDate today = LocalDate.now(clock);
        Instant now = Instant.now(clock);
        List<ServiceToken> tokens = loadTokens(queue.getId(), today);

        Optional<ServiceToken> inService = inServiceOf(tokens);
        if (inService.isPresent()) {
            throw new ConflictException("A service is already in progress for token "
                    + inService.get().getTokenNumber() + ".");
        }
        ServiceToken called = calledOf(tokens)
                .orElseThrow(() -> new BadRequestException("Call a patient before starting the service."));
        called.setStatus(ServiceTokenStatus.IN_SERVICE);
        called.setServiceStartedAt(now);
        tokenRepository.saveAndFlush(called);
        auditAction(actor, "SERVICE_STARTED", called, Map.of(), ipAddress);
        return finishAction(queue, today, tokens, now);
    }

    @Transactional
    public ServiceQueueView completeService(ServiceType serviceType, Long queueId, String email, String ipAddress) {
        User actor = requireActor(email);
        ServiceQueue queue = lockAvailableQueue(serviceType, queueId);
        LocalDate today = LocalDate.now(clock);
        Instant now = Instant.now(clock);
        List<ServiceToken> tokens = loadTokens(queue.getId(), today);

        ServiceToken inService = inServiceOf(tokens)
                .orElseThrow(() -> new BadRequestException("No service is currently in progress."));
        inService.setStatus(ServiceTokenStatus.COMPLETED);
        inService.setCompletedAt(now);
        inService.setClosedAt(now);
        inService.setCloseReason("Service completed");
        tokenRepository.saveAndFlush(inService);
        Map<String, Object> extra = new HashMap<>();
        if (inService.getServiceStartedAt() != null) {
            extra.put("durationSeconds", Math.max(0L, now.getEpochSecond() - inService.getServiceStartedAt().getEpochSecond()));
        }
        auditAction(actor, "SERVICE_COMPLETED", inService, extra, ipAddress);
        notificationService.serviceTokenCompleted(inService);
        return finishAction(queue, today, tokens, now);
    }

    @Transactional
    public ServiceQueueView cancelToken(ServiceType serviceType, Long queueId, Long tokenId, String reason,
                                        String email, String ipAddress) {
        User actor = requireActor(email);
        ServiceQueue queue = lockAvailableQueue(serviceType, queueId);
        LocalDate today = LocalDate.now(clock);
        Instant now = Instant.now(clock);
        List<ServiceToken> tokens = loadTokens(queue.getId(), today);

        ServiceToken token = tokens.stream()
                .filter(candidate -> candidate.getId().equals(tokenId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Service token not found."));
        if (token.getStatus() != ServiceTokenStatus.WAITING && token.getStatus() != ServiceTokenStatus.CALLED) {
            throw new ConflictException("Only waiting or called tokens can be cancelled.");
        }
        ServiceTokenStatus fromStatus = token.getStatus();
        String normalizedReason = reason == null || reason.isBlank() ? DEFAULT_CANCEL_REASON : truncate(reason, MAX_REASON_LENGTH);
        token.setStatus(ServiceTokenStatus.CANCELLED);
        token.setClosedAt(now);
        token.setCloseReason(normalizedReason);
        tokenRepository.saveAndFlush(token);
        Map<String, Object> extra = new HashMap<>();
        extra.put("reason", normalizedReason);
        extra.put("fromStatus", fromStatus.name());
        auditAction(actor, "SERVICE_TOKEN_CANCELLED", token, extra, ipAddress);
        notificationService.serviceTokenCancelled(token, normalizedReason);
        return finishAction(queue, today, tokens, now);
    }

    // ---- Public kiosk / display ----

    @Transactional(readOnly = true)
    public List<ServiceQueueOptionResponse> listKioskQueues() {
        List<ServiceQueueOptionResponse> options = new ArrayList<>();
        for (ServiceType type : ServiceType.values()) {
            queueRepository.findEnabledByType(type).stream()
                    .filter(this::isVisible)
                    .map(ServiceQueueOptionResponse::from)
                    .forEach(options::add);
        }
        return options;
    }

    @Transactional(readOnly = true)
    public ServiceQueueSnapshot getKioskSnapshot(Long queueId, LocalDate date) {
        ServiceQueue queue = queueRepository.findWithBranchById(queueId)
                .filter(this::isVisible)
                .orElseThrow(() -> new ResourceNotFoundException("Service queue not found."));
        LocalDate targetDate = date == null ? LocalDate.now(clock) : date;
        return buildSnapshot(queue, targetDate, loadTokens(queueId, targetDate), Instant.now(clock));
    }

    // ---- View assembly ----

    private ServiceQueueView finishAction(ServiceQueue queue, LocalDate today, List<ServiceToken> tokens, Instant now) {
        ServiceQueueView view = buildView(queue, today, tokens, now);
        broadcastService.publishAfterCommit(view.snapshot());
        return view;
    }

    private ServiceQueueView buildView(ServiceQueue queue, LocalDate date, List<ServiceToken> tokens, Instant now) {
        Optional<ServiceToken> inService = inServiceOf(tokens);
        Optional<ServiceToken> called = calledOf(tokens);
        List<ServiceToken> waiting = waitingOf(tokens);
        boolean actionable = date.equals(LocalDate.now(clock)) && isVisible(queue);

        List<ServiceTokenEntryView> recentlyClosed = tokens.stream()
                .filter(token -> token.getStatus().isClosed())
                .sorted(Comparator
                        .comparing(ServiceToken::getClosedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(ServiceToken::getSequenceNumber, Comparator.reverseOrder()))
                .limit(RECENTLY_CLOSED_LIMIT)
                .map(ServiceTokenEntryView::from)
                .toList();

        boolean hasInService = inService.isPresent();
        boolean hasCalled = called.isPresent();

        return new ServiceQueueView(
                queue.getId(),
                queue.getName(),
                queue.getCode(),
                queue.getServiceType(),
                queue.getBranch().getName(),
                queue.getBranch().getHospital().getName(),
                averageServiceMinutes(queue),
                date,
                now,
                buildSnapshot(queue, date, tokens, now),
                inService.map(ServiceTokenEntryView::from).orElse(null),
                called.map(ServiceTokenEntryView::from).orElse(null),
                waiting.stream().map(ServiceTokenEntryView::from).toList(),
                recentlyClosed,
                actionable && !hasInService && !hasCalled && !waiting.isEmpty(),
                actionable && hasCalled,
                actionable && hasCalled,
                actionable && hasCalled && !hasInService,
                actionable && hasInService);
    }

    private ServiceQueueSnapshot buildSnapshot(ServiceQueue queue, LocalDate date, List<ServiceToken> tokens, Instant now) {
        Optional<ServiceToken> inService = inServiceOf(tokens);
        Optional<ServiceToken> called = calledOf(tokens);
        List<ServiceToken> waiting = waitingOf(tokens);

        List<ServiceBoardItem> lineup = new ArrayList<>();
        called.ifPresent(token -> lineup.add(ServiceBoardItem.from(token)));
        waiting.forEach(token -> lineup.add(ServiceBoardItem.from(token)));

        ServiceQueueSnapshot.Counts counts = new ServiceQueueSnapshot.Counts(
                waiting.size(),
                called.isPresent() ? 1 : 0,
                inService.isPresent() ? 1 : 0,
                countStatus(tokens, ServiceTokenStatus.COMPLETED),
                countStatus(tokens, ServiceTokenStatus.SKIPPED),
                countStatus(tokens, ServiceTokenStatus.CANCELLED),
                tokens.size());

        return new ServiceQueueSnapshot(
                ServiceQueueSnapshot.EVENT_TYPE,
                queue.getId(),
                queue.getName(),
                queue.getCode(),
                queue.getServiceType(),
                queue.getBranch().getName(),
                queue.getBranch().getHospital().getName(),
                date,
                now,
                inService.map(ServiceBoardItem::from).orElse(null),
                called.map(ServiceBoardItem::from).orElse(null),
                List.copyOf(lineup),
                counts);
    }

    private ServiceQueueSummary toSummary(ServiceQueue queue, LocalDate date, List<ServiceToken> tokens) {
        return new ServiceQueueSummary(
                queue.getId(),
                queue.getName(),
                queue.getCode(),
                queue.getServiceType(),
                queue.getBranch().getName(),
                queue.getBranch().getHospital().getName(),
                date,
                averageServiceMinutes(queue),
                countStatus(tokens, ServiceTokenStatus.WAITING),
                countStatus(tokens, ServiceTokenStatus.CALLED),
                countStatus(tokens, ServiceTokenStatus.IN_SERVICE),
                countStatus(tokens, ServiceTokenStatus.COMPLETED),
                countStatus(tokens, ServiceTokenStatus.SKIPPED),
                countStatus(tokens, ServiceTokenStatus.CANCELLED),
                tokens.size());
    }

    // ---- Shared helpers ----

    private Optional<ServiceQueue> pickBranchQueue(Branch branch, ServiceType type) {
        if (!branch.isEnabled() || !branch.getHospital().isEnabled()) {
            return Optional.empty();
        }
        return queueRepository.findEnabledByBranchAndType(branch.getId(), type).stream().findFirst();
    }

    private List<ServiceToken> loadTokens(Long queueId, LocalDate tokenDate) {
        return tokenRepository.findByQueueIdAndTokenDateOrderBySequenceNumberAsc(queueId, tokenDate);
    }

    private List<ServiceToken> waitingOf(List<ServiceToken> tokens) {
        return tokens.stream()
                .filter(token -> token.getStatus() == ServiceTokenStatus.WAITING)
                .toList();
    }

    private Optional<ServiceToken> calledOf(List<ServiceToken> tokens) {
        return tokens.stream()
                .filter(token -> token.getStatus() == ServiceTokenStatus.CALLED)
                .max(Comparator
                        .comparing((ServiceToken token) -> token.getCalledAt() == null
                                ? Instant.EPOCH : token.getCalledAt())
                        .thenComparingInt(ServiceToken::getSequenceNumber));
    }

    private Optional<ServiceToken> inServiceOf(List<ServiceToken> tokens) {
        return tokens.stream()
                .filter(token -> token.getStatus() == ServiceTokenStatus.IN_SERVICE)
                .max(Comparator
                        .comparing((ServiceToken token) -> token.getServiceStartedAt() == null
                                ? Instant.EPOCH : token.getServiceStartedAt())
                        .thenComparingInt(ServiceToken::getSequenceNumber));
    }

    private int countStatus(List<ServiceToken> tokens, ServiceTokenStatus status) {
        return (int) tokens.stream().filter(token -> token.getStatus() == status).count();
    }

    private int averageServiceMinutes(ServiceQueue queue) {
        return Math.max(1, queue.getAvgServiceMinutes());
    }

    private boolean isVisible(ServiceQueue queue) {
        Branch branch = queue.getBranch();
        return queue.isEnabled() && branch.isEnabled() && branch.getHospital().isEnabled();
    }

    private ServiceQueue lockAvailableQueue(Long queueId) {
        ServiceQueue queue = queueRepository.findByIdForUpdate(queueId)
                .orElseThrow(() -> new ResourceNotFoundException("Service queue not found."));
        if (!isVisible(queue)) {
            throw new BadRequestException(QUEUE_UNAVAILABLE);
        }
        return queue;
    }

    private ServiceQueue lockAvailableQueue(ServiceType serviceType, Long queueId) {
        ServiceQueue queue = queueRepository.findByIdForUpdate(queueId)
                .filter(found -> found.getServiceType() == serviceType)
                .orElseThrow(() -> new ResourceNotFoundException("Service queue not found."));
        if (!isVisible(queue)) {
            throw new BadRequestException(QUEUE_UNAVAILABLE);
        }
        return queue;
    }

    private void auditAction(User actor, String action, ServiceToken token, Map<String, Object> extra,
                             String ipAddress) {
        Map<String, Object> details = new HashMap<>();
        details.put("tokenNumber", token.getTokenNumber());
        details.put("tokenDate", token.getTokenDate().toString());
        details.put("queueId", token.getQueue().getId());
        details.put("serviceType", token.getQueue().getServiceType().name());
        details.put("patientId", token.getPatient().getId());
        details.put("serviceName", token.getServiceName());
        details.put("status", token.getStatus().name());
        details.putAll(extra);
        if (token.getDoctor() != null) {
            details.put("doctorId", token.getDoctor().getId());
        }
        if (token.getAppointment() != null) {
            details.put("appointmentId", token.getAppointment().getId());
        }
        auditService.record(actor, action, "SERVICE_TOKEN", String.valueOf(token.getId()), details, ipAddress);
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

    private String truncate(String value, int maxLength) {
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
