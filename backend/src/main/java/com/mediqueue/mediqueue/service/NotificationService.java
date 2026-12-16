package com.mediqueue.mediqueue.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mediqueue.mediqueue.dto.MarkAllNotificationsReadResponse;
import com.mediqueue.mediqueue.dto.NotificationResponse;
import com.mediqueue.mediqueue.dto.UnreadCountResponse;
import com.mediqueue.mediqueue.entity.Appointment;
import com.mediqueue.mediqueue.entity.AppointmentStatus;
import com.mediqueue.mediqueue.entity.CheckInMethod;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.Notification;
import com.mediqueue.mediqueue.entity.NotificationType;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.QueueToken;
import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.ServiceQueue;
import com.mediqueue.mediqueue.entity.ServiceToken;
import com.mediqueue.mediqueue.entity.ServiceType;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.BadRequestException;
import com.mediqueue.mediqueue.exception.ResourceNotFoundException;
import com.mediqueue.mediqueue.repository.AppointmentRepository;
import com.mediqueue.mediqueue.repository.NotificationRepository;
import com.mediqueue.mediqueue.repository.UserRepository;

/**
 * Persisted in-app notification centre.
 *
 * Every notification is derived from a real appointment, token or queue event and is written in
 * the same transaction as that event. Recipients are resolved on the server (the patient's own
 * account, the doctor's account, enabled reception accounts) so a user can only ever read the
 * rows addressed to them. Nothing here calls an external SMS/WhatsApp provider.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("EEE d MMM uuuu", Locale.ENGLISH);
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);

    private static final int MAX_TITLE_LENGTH = 160;
    private static final int MAX_MESSAGE_LENGTH = 600;
    private static final int MAX_LINK_LENGTH = 200;
    private static final int MAX_DEDUPE_LENGTH = 160;

    private static final String LINK_PATIENT_HOME = "/patient";
    private static final String LINK_PATIENT_APPOINTMENTS = "/patient/appointments";
    private static final String LINK_PATIENT_TOKENS = "/patient/tokens";
    private static final String LINK_PATIENT_SERVICE_TOKENS = "/patient/service-tokens";
    private static final String LINK_DOCTOR_APPOINTMENTS = "/doctor/appointments";
    private static final String LINK_RECEPTION_APPOINTMENTS = "/reception/appointments";
    private static final String LINK_RECEPTION_QUEUE = "/reception/queue";

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final AuditService auditService;
    private final Clock clock;

    public NotificationService(NotificationRepository notificationRepository,
                               UserRepository userRepository,
                               AppointmentRepository appointmentRepository,
                               AuditService auditService,
                               Clock clock) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.appointmentRepository = appointmentRepository;
        this.auditService = auditService;
        this.clock = clock;
    }

    // ---- Per-user inbox (REST) ----

    @Transactional(readOnly = true)
    public Page<NotificationResponse> listForUser(String email, String filter, int page, int size) {
        User user = requireActor(email);
        String normalizedFilter = normalizeFilter(filter);
        Pageable pageable = PageRequest.of(clampPage(page), clampSize(size),
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<Notification> result = "unread".equals(normalizedFilter)
                ? notificationRepository.findByUserIdAndReadFalse(user.getId(), pageable)
                : notificationRepository.findByUserId(user.getId(), pageable);
        return result.map(NotificationResponse::from);
    }

    @Transactional(readOnly = true)
    public UnreadCountResponse unreadCount(String email) {
        User user = requireActor(email);
        return new UnreadCountResponse(notificationRepository.countByUserIdAndReadFalse(user.getId()));
    }

    @Transactional
    public NotificationResponse markRead(String email, Long notificationId, String ipAddress) {
        User user = requireActor(email);
        Notification notification = notificationRepository.findByIdAndUserId(notificationId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found."));
        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(Instant.now(clock));
            notificationRepository.saveAndFlush(notification);
            auditService.record(user, "NOTIFICATION_READ", "NOTIFICATION", String.valueOf(notification.getId()),
                    Map.of("type", notification.getType().name()), ipAddress);
        }
        return NotificationResponse.from(notification);
    }

    @Transactional
    public MarkAllNotificationsReadResponse markAllRead(String email, String ipAddress) {
        User user = requireActor(email);
        List<Notification> unread = notificationRepository.findByUserIdAndReadFalse(user.getId());
        Instant now = Instant.now(clock);
        for (Notification notification : unread) {
            notification.setRead(true);
            notification.setReadAt(now);
        }
        if (!unread.isEmpty()) {
            notificationRepository.saveAllAndFlush(unread);
            auditService.record(user, "NOTIFICATIONS_READ_ALL", "USER", String.valueOf(user.getId()),
                    Map.of("updated", unread.size()), ipAddress);
        }
        long remaining = notificationRepository.countByUserIdAndReadFalse(user.getId());
        return new MarkAllNotificationsReadResponse(unread.size(), remaining);
    }

    // ---- Event-driven generation ----

    @Transactional
    public void welcome(User user) {
        create(user, NotificationType.WELCOME, "Welcome to MediQueue",
                "Hi " + user.getFullName() + ", your patient account is ready. You can book appointments, "
                        + "receive digital tokens and follow your live queue from this portal.",
                LINK_PATIENT_HOME, "USER", idOf(user.getId()), null);
    }

    @Transactional
    public void appointmentBooked(Appointment appointment, QueueToken token) {
        Doctor doctor = appointment.getDoctor();
        Patient patient = appointment.getPatient();
        String when = when(appointment);
        String tokenNumber = token == null ? null : token.getTokenNumber();
        String tokenSentence = tokenNumber == null
                ? ""
                : " Token " + tokenNumber + " has been issued — open My Tokens to view the QR pass.";
        create(patient.getUser(), NotificationType.APPOINTMENT_BOOKED, "Appointment confirmed",
                "Your appointment with " + doctorName(doctor) + " (" + departmentName(doctor) + ") on " + when
                        + " is confirmed." + tokenSentence,
                LINK_PATIENT_APPOINTMENTS, "APPOINTMENT", idOf(appointment.getId()), null);
        create(doctor.getUser(), NotificationType.APPOINTMENT_BOOKED, "New appointment booked",
                patient.getUser().getFullName() + " booked " + when + " with you (" + departmentName(doctor) + ")."
                        + (tokenNumber == null ? "" : " Token " + tokenNumber + " issued."),
                LINK_DOCTOR_APPOINTMENTS, "APPOINTMENT", idOf(appointment.getId()), null);
    }

    @Transactional
    public void appointmentRescheduled(Appointment appointment, QueueToken newToken, Doctor previousDoctor,
                                       LocalDate previousDate, LocalTime previousStart) {
        Doctor doctor = appointment.getDoctor();
        Patient patient = appointment.getPatient();
        String when = when(appointment);
        String tokenNumber = newToken == null ? null : newToken.getTokenNumber();
        String tokenSentence = tokenNumber == null
                ? ""
                : " New token " + tokenNumber + " has been issued and the previous token is cancelled.";
        create(patient.getUser(), NotificationType.APPOINTMENT_RESCHEDULED, "Appointment rescheduled",
                "Your appointment has been moved to " + when + " with " + doctorName(doctor) + " ("
                        + departmentName(doctor) + ", " + branchName(doctor) + ")." + tokenSentence,
                LINK_PATIENT_APPOINTMENTS, "APPOINTMENT", idOf(appointment.getId()), null);
        String patientName = patient.getUser().getFullName();
        create(doctor.getUser(), NotificationType.APPOINTMENT_RESCHEDULED, "Appointment rescheduled",
                patientName + "'s appointment has been moved to " + when + " with you."
                        + (tokenNumber == null ? "" : " New token " + tokenNumber + " issued."),
                LINK_DOCTOR_APPOINTMENTS, "APPOINTMENT", idOf(appointment.getId()), null);
        if (previousDoctor != null && !Objects.equals(previousDoctor.getId(), doctor.getId())) {
            create(previousDoctor.getUser(), NotificationType.APPOINTMENT_RESCHEDULED,
                    "Appointment moved to another doctor",
                    patientName + "'s appointment on " + formatDate(previousDate) + " at "
                            + formatTime(previousStart) + " was moved to " + doctorName(doctor) + ".",
                    LINK_DOCTOR_APPOINTMENTS, "APPOINTMENT", idOf(appointment.getId()), null);
        }
    }

    @Transactional
    public void appointmentCancelled(Appointment appointment, User actor, String actorRole) {
        Doctor doctor = appointment.getDoctor();
        Patient patient = appointment.getPatient();
        String when = when(appointment);
        String reason = appointment.getCancellationReason();
        String reasonSentence = reason == null ? "" : " Reason: " + reason + ".";
        create(patient.getUser(), NotificationType.APPOINTMENT_CANCELLED, "Appointment cancelled",
                "Your appointment with " + doctorName(doctor) + " on " + when + " was cancelled."
                        + reasonSentence + " Any active token for this visit is no longer valid.",
                LINK_PATIENT_APPOINTMENTS, "APPOINTMENT", idOf(appointment.getId()), null);
        String patientName = patient.getUser().getFullName();
        boolean actorIsDoctor = actor != null && Objects.equals(actor.getId(), doctor.getUser().getId());
        if (!actorIsDoctor) {
            String byWhom = "PATIENT".equals(actorRole) ? " by the patient" : "";
            create(doctor.getUser(), NotificationType.APPOINTMENT_CANCELLED, "Appointment cancelled",
                    patientName + "'s appointment on " + when + " was cancelled" + byWhom + "." + reasonSentence,
                    LINK_DOCTOR_APPOINTMENTS, "APPOINTMENT", idOf(appointment.getId()), null);
        }
        if ("PATIENT".equals(actorRole)) {
            notifyReceptionists(NotificationType.APPOINTMENT_CANCELLED, "Appointment slot released",
                    patientName + " cancelled their appointment with " + doctorName(doctor) + " on " + when
                            + ". The slot is now available for booking.",
                    LINK_RECEPTION_APPOINTMENTS, "APPOINTMENT", idOf(appointment.getId()));
        }
    }

    @Transactional
    public void appointmentStatusChanged(Appointment appointment, AppointmentStatus status) {
        Doctor doctor = appointment.getDoctor();
        Patient patient = appointment.getPatient();
        String when = when(appointment);
        if (status == AppointmentStatus.COMPLETED) {
            create(patient.getUser(), NotificationType.APPOINTMENT_COMPLETED, "Visit completed",
                    "Your appointment with " + doctorName(doctor) + " on " + when + " is marked completed. "
                            + "Thank you for visiting " + hospitalName(doctor) + ".",
                    LINK_PATIENT_APPOINTMENTS, "APPOINTMENT", idOf(appointment.getId()), null);
        } else if (status == AppointmentStatus.NO_SHOW) {
            create(patient.getUser(), NotificationType.APPOINTMENT_NO_SHOW, "Appointment marked no-show",
                    "Your appointment with " + doctorName(doctor) + " on " + when + " was marked as a no-show. "
                            + "Please contact the hospital reception if you think this is a mistake.",
                    LINK_PATIENT_APPOINTMENTS, "APPOINTMENT", idOf(appointment.getId()), null);
        }
    }

    @Transactional
    public void walkInTokenIssued(QueueToken token) {
        Doctor doctor = token.getDoctor();
        create(token.getPatient().getUser(), NotificationType.TOKEN_ISSUED,
                "Walk-in token issued — " + token.getTokenNumber(),
                "Walk-in token " + token.getTokenNumber() + " for " + doctorName(doctor) + " ("
                        + departmentName(doctor) + ") was issued on " + formatDate(token.getTokenDate())
                        + " and you are checked in. Please wait until your token is called.",
                LINK_PATIENT_TOKENS, "QUEUE_TOKEN", idOf(token.getId()), null);
    }

    @Transactional
    public void tokenCheckedIn(QueueToken token, CheckInMethod method) {
        Doctor doctor = token.getDoctor();
        String methodPhrase = switch (method) {
            case KIOSK_QR -> "at the self-service kiosk";
            case RECEPTION_QR -> "by reception (QR verified)";
            case RECEPTION_MANUAL -> "by reception";
            case WALK_IN -> "as a walk-in";
        };
        create(token.getPatient().getUser(), NotificationType.TOKEN_CHECKED_IN,
                "Checked in — " + token.getTokenNumber(),
                "Token " + token.getTokenNumber() + " for " + doctorName(doctor) + " (" + departmentName(doctor)
                        + ") is checked in " + methodPhrase
                        + ". Please wait in the waiting area until your token is called.",
                LINK_PATIENT_TOKENS, "QUEUE_TOKEN", idOf(token.getId()), null);
        if (method == CheckInMethod.KIOSK_QR) {
            notifyReceptionists(NotificationType.KIOSK_CHECK_IN, "Kiosk check-in",
                    token.getPatient().getUser().getFullName() + " checked in at the kiosk with token "
                            + token.getTokenNumber() + " for " + doctorName(doctor) + " on "
                            + formatDate(token.getTokenDate()) + ".",
                    LINK_RECEPTION_QUEUE, "QUEUE_TOKEN", idOf(token.getId()));
        }
    }

    @Transactional
    public void queueTokenCalled(QueueToken token) {
        Doctor doctor = token.getDoctor();
        create(token.getPatient().getUser(), NotificationType.TOKEN_CALLED,
                "Your token has been called — " + token.getTokenNumber(),
                "Token " + token.getTokenNumber() + " is being called now for " + doctorName(doctor) + " ("
                        + departmentName(doctor) + "). Please proceed to the doctor's room.",
                LINK_PATIENT_TOKENS, "QUEUE_TOKEN", idOf(token.getId()), null);
    }

    @Transactional
    public void queueTokenRecalled(QueueToken token) {
        Doctor doctor = token.getDoctor();
        create(token.getPatient().getUser(), NotificationType.TOKEN_RECALLED,
                "Token recalled — " + token.getTokenNumber(),
                "Your token " + token.getTokenNumber() + " is being recalled (call #" + token.getCallCount()
                        + ") for " + doctorName(doctor) + " (" + departmentName(doctor)
                        + "). Please proceed to the doctor's room right away.",
                LINK_PATIENT_TOKENS, "QUEUE_TOKEN", idOf(token.getId()), null);
    }

    @Transactional
    public void queueTokenSkipped(QueueToken token, String reason) {
        Doctor doctor = token.getDoctor();
        create(token.getPatient().getUser(), NotificationType.TOKEN_SKIPPED,
                "Token skipped — " + token.getTokenNumber(),
                "Token " + token.getTokenNumber() + " for " + doctorName(doctor) + " was skipped: " + reason
                        + ". Please contact the reception desk if you are still waiting.",
                LINK_PATIENT_TOKENS, "QUEUE_TOKEN", idOf(token.getId()), null);
    }

    @Transactional
    public void consultationStarted(QueueToken token) {
        Doctor doctor = token.getDoctor();
        create(token.getPatient().getUser(), NotificationType.CONSULTATION_STARTED, "Consultation started",
                "Your consultation with " + doctorName(doctor) + " has started for token "
                        + token.getTokenNumber() + ".",
                LINK_PATIENT_TOKENS, "QUEUE_TOKEN", idOf(token.getId()), null);
    }

    @Transactional
    public void consultationCompleted(QueueToken token) {
        Doctor doctor = token.getDoctor();
        create(token.getPatient().getUser(), NotificationType.CONSULTATION_COMPLETED, "Consultation completed",
                "Your consultation with " + doctorName(doctor) + " (token " + token.getTokenNumber()
                        + ") is complete. Please follow the doctor's advice and collect any prescriptions or "
                        + "reports from the hospital counters.",
                LINK_PATIENT_TOKENS, "QUEUE_TOKEN", idOf(token.getId()), null);
    }

    /** Fires once per token when it becomes the first checked-in patient waiting in its doctor's queue. */
    @Transactional
    public void nextInLine(QueueToken token) {
        Doctor doctor = token.getDoctor();
        create(token.getPatient().getUser(), NotificationType.QUEUE_NEAR_TURN, "You are next in line",
                "You are next for " + doctorName(doctor) + " (" + departmentName(doctor) + "). Token "
                        + token.getTokenNumber() + " — please stay near the consultation room.",
                LINK_PATIENT_TOKENS, "QUEUE_TOKEN", idOf(token.getId()), "NEAR_TURN:" + token.getId());
    }

    /**
     * Creates one day-before reminder per booked appointment for tomorrow. The dedupe key includes
     * the appointment id and date, so repeated runs are no-ops and a rescheduled visit gets a fresh
     * reminder for its new date.
     */
    @Transactional
    public int sendAppointmentReminders() {
        LocalDate tomorrow = LocalDate.now(clock).plusDays(1);
        List<Appointment> appointments = appointmentRepository
                .findByAppointmentDateAndStatusOrderByStartTimeAsc(tomorrow, AppointmentStatus.BOOKED);
        int created = 0;
        for (Appointment appointment : appointments) {
            Doctor doctor = appointment.getDoctor();
            String dedupeKey = "APPOINTMENT_REMINDER:" + appointment.getId() + ":" + tomorrow;
            Notification notification = create(appointment.getPatient().getUser(),
                    NotificationType.APPOINTMENT_REMINDER, "Appointment reminder",
                    "Reminder: your appointment with " + doctorName(doctor) + " (" + departmentName(doctor)
                            + ", " + branchName(doctor) + ") is tomorrow, " + when(appointment)
                            + ". Please carry your token QR pass and check in on time.",
                    LINK_PATIENT_APPOINTMENTS, "APPOINTMENT", idOf(appointment.getId()), dedupeKey);
            if (notification != null) {
                created++;
            }
        }
        return created;
    }

    // ---- Laboratory & pharmacy service queues (Phase 8) ----

    @Transactional
    public void serviceTokenIssued(ServiceToken token) {
        ServiceQueue queue = token.getQueue();
        String typeLabel = queue.getServiceType().label();
        Doctor doctor = token.getDoctor();
        String orderedBy = doctor == null ? "" : " by " + doctorName(doctor);
        create(token.getPatient().getUser(), NotificationType.SERVICE_TOKEN_ISSUED,
                typeLabel + " token issued — " + token.getTokenNumber(),
                "Your " + typeLabel.toLowerCase(Locale.ROOT) + " service token " + token.getTokenNumber() + " for "
                        + token.getServiceName() + " at " + queue.getName() + " (" + queueBranch(queue) + ", "
                        + queueHospital(queue) + ") was ordered" + orderedBy + " on " + formatDate(token.getTokenDate())
                        + ". It is now waiting in the queue — please reach the counter and wait until your token is called.",
                LINK_PATIENT_SERVICE_TOKENS, "SERVICE_TOKEN", idOf(token.getId()), null);
    }

    @Transactional
    public void serviceTokenCalled(ServiceToken token) {
        ServiceQueue queue = token.getQueue();
        String typeLabel = queue.getServiceType().label();
        create(token.getPatient().getUser(), NotificationType.SERVICE_TOKEN_CALLED,
                typeLabel + " token called — " + token.getTokenNumber(),
                "Token " + token.getTokenNumber() + " is being called now for " + token.getServiceName() + " at "
                        + queue.getName() + " (" + queueBranch(queue) + "). Please proceed to the counter.",
                LINK_PATIENT_SERVICE_TOKENS, "SERVICE_TOKEN", idOf(token.getId()), null);
    }

    @Transactional
    public void serviceTokenRecalled(ServiceToken token) {
        ServiceQueue queue = token.getQueue();
        String typeLabel = queue.getServiceType().label();
        create(token.getPatient().getUser(), NotificationType.SERVICE_TOKEN_RECALLED,
                typeLabel + " token recalled — " + token.getTokenNumber(),
                "Your token " + token.getTokenNumber() + " is being recalled (call #" + token.getCallCount()
                        + ") for " + token.getServiceName() + " at " + queue.getName() + " (" + queueBranch(queue)
                        + "). Please proceed to the counter right away.",
                LINK_PATIENT_SERVICE_TOKENS, "SERVICE_TOKEN", idOf(token.getId()), null);
    }

    @Transactional
    public void serviceTokenSkipped(ServiceToken token, String reason) {
        ServiceQueue queue = token.getQueue();
        String typeLabel = queue.getServiceType().label();
        create(token.getPatient().getUser(), NotificationType.SERVICE_TOKEN_SKIPPED,
                typeLabel + " token skipped — " + token.getTokenNumber(),
                "Token " + token.getTokenNumber() + " for " + token.getServiceName() + " at " + queue.getName()
                        + " was skipped: " + reason + ". Please contact the counter staff if you are still waiting.",
                LINK_PATIENT_SERVICE_TOKENS, "SERVICE_TOKEN", idOf(token.getId()), null);
    }

    @Transactional
    public void serviceTokenCompleted(ServiceToken token) {
        ServiceQueue queue = token.getQueue();
        String typeLabel = queue.getServiceType().label();
        String nextStep = queue.getServiceType() == ServiceType.LABORATORY
                ? " Please collect your reports from the counter."
                : " Please collect your medicines at the counter.";
        create(token.getPatient().getUser(), NotificationType.SERVICE_TOKEN_COMPLETED,
                typeLabel + " service completed",
                "Your " + typeLabel.toLowerCase(Locale.ROOT) + " service for " + token.getServiceName()
                        + " (token " + token.getTokenNumber() + ") at " + queue.getName() + " ("
                        + queueBranch(queue) + ") is complete." + nextStep,
                LINK_PATIENT_SERVICE_TOKENS, "SERVICE_TOKEN", idOf(token.getId()), null);
    }

    @Transactional
    public void serviceTokenCancelled(ServiceToken token, String reason) {
        ServiceQueue queue = token.getQueue();
        String typeLabel = queue.getServiceType().label();
        create(token.getPatient().getUser(), NotificationType.SERVICE_TOKEN_CANCELLED,
                typeLabel + " token cancelled — " + token.getTokenNumber(),
                "Your " + typeLabel.toLowerCase(Locale.ROOT) + " service token " + token.getTokenNumber() + " for "
                        + token.getServiceName() + " at " + queue.getName() + " was cancelled: " + reason
                        + ". Please contact the counter staff for help.",
                LINK_PATIENT_SERVICE_TOKENS, "SERVICE_TOKEN", idOf(token.getId()), null);
    }

    // ---- Internal helpers ----

    private Notification create(User recipient, NotificationType type, String title, String message,
                                String link, String entityType, String entityId, String dedupeKey) {
        if (recipient == null) {
            return null;
        }
        String safeDedupeKey = dedupeKey == null ? null : truncate(dedupeKey, MAX_DEDUPE_LENGTH);
        if (safeDedupeKey != null && recipient.getId() != null
                && notificationRepository.existsByUserIdAndDedupeKey(recipient.getId(), safeDedupeKey)) {
            return null;
        }
        Notification notification = new Notification();
        notification.setUser(recipient);
        notification.setType(type);
        notification.setTitle(truncate(title, MAX_TITLE_LENGTH));
        notification.setMessage(truncate(message, MAX_MESSAGE_LENGTH));
        notification.setLink(link == null ? null : truncate(link, MAX_LINK_LENGTH));
        notification.setEntityType(entityType);
        notification.setEntityId(entityId);
        notification.setDedupeKey(safeDedupeKey);
        notification.setRead(false);
        try {
            notificationRepository.saveAndFlush(notification);
            return notification;
        } catch (DataIntegrityViolationException ex) {
            log.warn("Skipped duplicate notification type={} user={}: {}", type, recipient.getId(),
                    ex.getMostSpecificCause().getMessage());
            return null;
        }
    }

    private void notifyReceptionists(NotificationType type, String title, String message, String link,
                                     String entityType, String entityId) {
        List<User> receptionists = userRepository.findByRoleAndEnabledTrueOrderByFullNameAsc(Role.RECEPTIONIST);
        for (User receptionist : receptionists) {
            create(receptionist, type, title, message, link, entityType, entityId, null);
        }
    }

    private User requireActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
    }

    private String normalizeFilter(String filter) {
        if (filter == null || filter.isBlank()) {
            return "all";
        }
        String normalized = filter.trim().toLowerCase(Locale.ROOT);
        if (!normalized.equals("all") && !normalized.equals("unread")) {
            throw new BadRequestException("Unknown filter. Use all or unread.");
        }
        return normalized;
    }

    private int clampPage(int page) {
        return Math.max(page, 0);
    }

    private int clampSize(int size) {
        return Math.min(Math.max(size, 1), 100);
    }

    private String when(Appointment appointment) {
        return formatDate(appointment.getAppointmentDate()) + " at " + formatTime(appointment.getStartTime());
    }

    private String formatDate(LocalDate date) {
        return date == null ? "" : date.format(DATE_FORMAT);
    }

    private String formatTime(LocalTime time) {
        return time == null ? "" : time.format(TIME_FORMAT);
    }

    private String doctorName(Doctor doctor) {
        // Doctor account names already carry their title (for example "Dr. Vikram Mehta").
        return doctor.getUser().getFullName();
    }

    private String departmentName(Doctor doctor) {
        return doctor.getDepartment().getName();
    }

    private String branchName(Doctor doctor) {
        return doctor.getDepartment().getBranch().getName();
    }

    private String hospitalName(Doctor doctor) {
        return doctor.getDepartment().getBranch().getHospital().getName();
    }

    private String queueBranch(ServiceQueue queue) {
        return queue.getBranch().getName();
    }

    private String queueHospital(ServiceQueue queue) {
        return queue.getBranch().getHospital().getName();
    }

    private String idOf(Long id) {
        return id == null ? null : String.valueOf(id);
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
