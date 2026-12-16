package com.mediqueue.mediqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

import com.mediqueue.mediqueue.dto.MarkAllNotificationsReadResponse;
import com.mediqueue.mediqueue.dto.NotificationResponse;
import com.mediqueue.mediqueue.dto.UnreadCountResponse;
import com.mediqueue.mediqueue.entity.Appointment;
import com.mediqueue.mediqueue.entity.AppointmentStatus;
import com.mediqueue.mediqueue.entity.Branch;
import com.mediqueue.mediqueue.entity.CheckInMethod;
import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.Hospital;
import com.mediqueue.mediqueue.entity.Notification;
import com.mediqueue.mediqueue.entity.NotificationType;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.QueueToken;
import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.ServiceQueue;
import com.mediqueue.mediqueue.entity.ServiceToken;
import com.mediqueue.mediqueue.entity.ServiceTokenStatus;
import com.mediqueue.mediqueue.entity.ServiceType;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.BadRequestException;
import com.mediqueue.mediqueue.exception.ResourceNotFoundException;
import com.mediqueue.mediqueue.repository.AppointmentRepository;
import com.mediqueue.mediqueue.repository.NotificationRepository;
import com.mediqueue.mediqueue.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NotificationServiceTest {

    private static final String IP = "127.0.0.1";
    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    // Tuesday 15 Dec 2026, 10:00 IST
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-15T04:30:00Z"), ZONE);
    private static final Instant NOW = Instant.parse("2026-12-15T04:30:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);
    private static final LocalDate TOMORROW = LocalDate.of(2026, 12, 16);
    private static final Long TOKEN_ID = 500L;
    private static final Long APPOINTMENT_ID = 300L;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private AuditService auditService;

    private NotificationService service;

    private Hospital hospital;
    private Branch branch;
    private Department department;
    private Doctor doctor;
    private User patientUser;
    private Patient patient;
    private User receptionistUser;
    private User secondReceptionistUser;
    private User previousDoctorUser;
    private Doctor previousDoctor;
    private Appointment appointment;

    @BeforeEach
    void setUp() {
        service = new NotificationService(notificationRepository, userRepository, appointmentRepository,
                auditService, FIXED_CLOCK);

        hospital = new Hospital();
        hospital.setId(1L);
        hospital.setName("Sunrise Hospital");
        hospital.setEnabled(true);

        branch = new Branch();
        branch.setId(2L);
        branch.setHospital(hospital);
        branch.setName("Kothrud Branch");
        branch.setEnabled(true);

        department = new Department();
        department.setId(3L);
        department.setBranch(branch);
        department.setName("Cardiology");
        department.setEnabled(true);

        User doctorUser = new User();
        doctorUser.setId(30L);
        doctorUser.setEmail("dr.vikram.mehta@mediqueue.test");
        doctorUser.setFullName("Dr. Vikram Mehta");
        doctorUser.setRole(Role.DOCTOR);
        doctorUser.setEnabled(true);

        doctor = new Doctor();
        doctor.setId(4L);
        doctor.setUser(doctorUser);
        doctor.setDepartment(department);
        doctor.setEnabled(true);

        previousDoctorUser = new User();
        previousDoctorUser.setId(33L);
        previousDoctorUser.setEmail("dr.sneha.iyer@mediqueue.test");
        previousDoctorUser.setFullName("Dr. Sneha Iyer");
        previousDoctorUser.setRole(Role.DOCTOR);
        previousDoctorUser.setEnabled(true);

        previousDoctor = new Doctor();
        previousDoctor.setId(8L);
        previousDoctor.setUser(previousDoctorUser);
        previousDoctor.setDepartment(department);
        previousDoctor.setEnabled(true);

        patientUser = new User();
        patientUser.setId(40L);
        patientUser.setEmail("asha.rao@example.com");
        patientUser.setFullName("Asha Rao");
        patientUser.setRole(Role.PATIENT);
        patientUser.setEnabled(true);

        patient = new Patient();
        ReflectionTestUtils.setField(patient, "id", 5L);
        patient.setUser(patientUser);

        receptionistUser = new User();
        receptionistUser.setId(31L);
        receptionistUser.setEmail("ravi.reception@mediqueue.test");
        receptionistUser.setFullName("Ravi Reception");
        receptionistUser.setRole(Role.RECEPTIONIST);
        receptionistUser.setEnabled(true);

        secondReceptionistUser = new User();
        secondReceptionistUser.setId(32L);
        secondReceptionistUser.setEmail("meera.reception@mediqueue.test");
        secondReceptionistUser.setFullName("Meera Reception");
        secondReceptionistUser.setRole(Role.RECEPTIONIST);
        secondReceptionistUser.setEnabled(true);

        appointment = new Appointment();
        appointment.setId(APPOINTMENT_ID);
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setAppointmentDate(TODAY);
        appointment.setStartTime(LocalTime.of(10, 0));
        appointment.setEndTime(LocalTime.of(10, 20));
        appointment.setStatus(AppointmentStatus.BOOKED);

        lenient().when(notificationRepository.saveAndFlush(any(Notification.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        lenient().when(notificationRepository.saveAllAndFlush(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));
        lenient().when(userRepository.findByRoleAndEnabledTrueOrderByFullNameAsc(Role.RECEPTIONIST))
                .thenReturn(List.of(receptionistUser, secondReceptionistUser));
    }

    private QueueToken token() {
        QueueToken token = new QueueToken();
        token.setId(TOKEN_ID);
        token.setSequenceNumber(1);
        token.setTokenNumber("T-001");
        token.setTokenDate(TODAY);
        token.setAppointment(appointment);
        token.setPatient(patient);
        token.setDoctor(doctor);
        token.setCallCount(2);
        return token;
    }

    private Notification notification(Long id, NotificationType type, boolean read) {
        Notification notification = new Notification();
        notification.setId(id);
        notification.setUser(patientUser);
        notification.setType(type);
        notification.setTitle("Title " + id);
        notification.setMessage("Message " + id);
        notification.setRead(read);
        if (read) {
            notification.setReadAt(NOW.minusSeconds(60));
        }
        notification.setCreatedAt(NOW.minusSeconds(120));
        return notification;
    }

    private List<Notification> savedNotifications() {
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, org.mockito.Mockito.atLeastOnce()).saveAndFlush(captor.capture());
        return captor.getAllValues();
    }

    // ---- inbox ----

    @Test
    void listForUser_returnsAllNotificationsByDefault() {
        when(userRepository.findByEmailIgnoreCase("asha.rao@example.com")).thenReturn(Optional.of(patientUser));
        Page<Notification> page = new PageImpl<>(List.of(notification(11L, NotificationType.QUEUE_NEAR_TURN, false)));
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        when(notificationRepository.findByUserId(eq(40L), pageableCaptor.capture())).thenReturn(page);

        Page<NotificationResponse> result = service.listForUser("asha.rao@example.com", " ", 0, 10);

        assertThat(result.getTotalElements()).isEqualTo(1);
        NotificationResponse response = result.getContent().get(0);
        assertThat(response.id()).isEqualTo(11L);
        assertThat(response.type()).isEqualTo(NotificationType.QUEUE_NEAR_TURN);
        assertThat(response.category()).isEqualTo("QUEUE");
        assertThat(response.title()).isEqualTo("Title 11");
        assertThat(response.message()).isEqualTo("Message 11");
        assertThat(response.read()).isFalse();
        assertThat(response.readAt()).isNull();
        assertThat(response.createdAt()).isEqualTo(NOW.minusSeconds(120));

        Pageable pageable = pageableCaptor.getValue();
        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(10);
        assertThat(pageable.getSort()).isEqualTo(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        verify(notificationRepository, never()).findByUserIdAndReadFalse(any(), any());
    }

    @Test
    void listForUser_filtersUnreadAndClampsPaging() {
        when(userRepository.findByEmailIgnoreCase("asha.rao@example.com")).thenReturn(Optional.of(patientUser));
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        when(notificationRepository.findByUserIdAndReadFalse(eq(40L), pageableCaptor.capture()))
                .thenReturn(Page.empty());

        Page<NotificationResponse> result = service.listForUser("asha.rao@example.com", "  UNREAD ", -3, 500);

        assertThat(result.getContent()).isEmpty();
        assertThat(pageableCaptor.getValue().getPageNumber()).isZero();
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(100);
        verify(notificationRepository, never()).findByUserId(any(), any());
    }

    @Test
    void listForUser_clampsSmallPageSizeToOne() {
        when(userRepository.findByEmailIgnoreCase("asha.rao@example.com")).thenReturn(Optional.of(patientUser));
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        when(notificationRepository.findByUserId(eq(40L), pageableCaptor.capture()))
                .thenReturn(Page.empty());

        service.listForUser("asha.rao@example.com", "all", 2, 0);

        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(1);
    }

    @Test
    void listForUser_rejectsUnknownFilter() {
        when(userRepository.findByEmailIgnoreCase("asha.rao@example.com")).thenReturn(Optional.of(patientUser));

        assertThatThrownBy(() -> service.listForUser("asha.rao@example.com", "archived", 0, 10))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Unknown filter. Use all or unread.");

        verify(notificationRepository, never()).findByUserId(any(), any());
        verify(notificationRepository, never()).findByUserIdAndReadFalse(any(), any());
    }

    @Test
    void listForUser_throwsNotFoundForUnknownActor() {
        when(userRepository.findByEmailIgnoreCase("ghost@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.listForUser("ghost@example.com", "all", 0, 10))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("User account not found.");
    }

    @Test
    void unreadCount_returnsCountForAuthenticatedUser() {
        when(userRepository.findByEmailIgnoreCase("asha.rao@example.com")).thenReturn(Optional.of(patientUser));
        when(notificationRepository.countByUserIdAndReadFalse(40L)).thenReturn(4L);

        UnreadCountResponse response = service.unreadCount("asha.rao@example.com");

        assertThat(response.unread()).isEqualTo(4L);
    }

    @Test
    void markRead_marksUnreadNotificationAndRecordsAudit() {
        when(userRepository.findByEmailIgnoreCase("asha.rao@example.com")).thenReturn(Optional.of(patientUser));
        Notification unread = notification(11L, NotificationType.TOKEN_CALLED, false);
        when(notificationRepository.findByIdAndUserId(11L, 40L)).thenReturn(Optional.of(unread));

        NotificationResponse response = service.markRead("asha.rao@example.com", 11L, IP);

        assertThat(response.read()).isTrue();
        assertThat(response.readAt()).isEqualTo(NOW);
        assertThat(unread.isRead()).isTrue();
        assertThat(unread.getReadAt()).isEqualTo(NOW);
        verify(notificationRepository).saveAndFlush(unread);
        verify(auditService).record(patientUser, "NOTIFICATION_READ", "NOTIFICATION", "11",
                Map.of("type", "TOKEN_CALLED"), IP);
    }

    @Test
    void markRead_isIdempotentForAlreadyReadNotification() {
        when(userRepository.findByEmailIgnoreCase("asha.rao@example.com")).thenReturn(Optional.of(patientUser));
        Notification read = notification(11L, NotificationType.TOKEN_CALLED, true);
        when(notificationRepository.findByIdAndUserId(11L, 40L)).thenReturn(Optional.of(read));

        NotificationResponse response = service.markRead("asha.rao@example.com", 11L, IP);

        assertThat(response.read()).isTrue();
        assertThat(read.getReadAt()).isEqualTo(NOW.minusSeconds(60));
        verify(notificationRepository, never()).saveAndFlush(any(Notification.class));
        verify(auditService, never()).record(any(), any(), any(), any(), anyMap(), any());
    }

    @Test
    void markRead_rejectsMissingOrForeignNotification() {
        when(userRepository.findByEmailIgnoreCase("asha.rao@example.com")).thenReturn(Optional.of(patientUser));
        when(notificationRepository.findByIdAndUserId(999L, 40L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.markRead("asha.rao@example.com", 999L, IP))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Notification not found.");

        verify(notificationRepository, never()).saveAndFlush(any(Notification.class));
        verify(auditService, never()).record(any(), any(), any(), any(), anyMap(), any());
    }

    @Test
    void markAllRead_marksEveryUnreadNotificationAndRecordsAudit() {
        when(userRepository.findByEmailIgnoreCase("asha.rao@example.com")).thenReturn(Optional.of(patientUser));
        Notification first = notification(11L, NotificationType.TOKEN_CALLED, false);
        Notification second = notification(12L, NotificationType.QUEUE_NEAR_TURN, false);
        when(notificationRepository.findByUserIdAndReadFalse(40L)).thenReturn(List.of(first, second));
        when(notificationRepository.countByUserIdAndReadFalse(40L)).thenReturn(0L);

        MarkAllNotificationsReadResponse response = service.markAllRead("asha.rao@example.com", IP);

        assertThat(response.updated()).isEqualTo(2);
        assertThat(response.unread()).isZero();
        assertThat(first.isRead()).isTrue();
        assertThat(second.isRead()).isTrue();
        assertThat(first.getReadAt()).isEqualTo(NOW);
        assertThat(second.getReadAt()).isEqualTo(NOW);
        verify(notificationRepository).saveAllAndFlush(List.of(first, second));
        verify(auditService).record(patientUser, "NOTIFICATIONS_READ_ALL", "USER", "40",
                Map.of("updated", 2), IP);
    }

    @Test
    void markAllRead_whenNothingUnreadSkipsSaveAndAudit() {
        when(userRepository.findByEmailIgnoreCase("asha.rao@example.com")).thenReturn(Optional.of(patientUser));
        when(notificationRepository.findByUserIdAndReadFalse(40L)).thenReturn(List.of());
        when(notificationRepository.countByUserIdAndReadFalse(40L)).thenReturn(0L);

        MarkAllNotificationsReadResponse response = service.markAllRead("asha.rao@example.com", IP);

        assertThat(response.updated()).isZero();
        assertThat(response.unread()).isZero();
        verify(notificationRepository, never()).saveAllAndFlush(any());
        verify(auditService, never()).record(any(), any(), any(), any(), anyMap(), any());
    }

    // ---- event-driven generation ----

    @Test
    void welcome_notifiesNewPatient() {
        service.welcome(patientUser);

        Notification saved = savedNotifications().get(0);
        assertThat(saved.getUser()).isSameAs(patientUser);
        assertThat(saved.getType()).isEqualTo(NotificationType.WELCOME);
        assertThat(saved.getTitle()).isEqualTo("Welcome to MediQueue");
        assertThat(saved.getMessage()).isEqualTo("Hi Asha Rao, your patient account is ready. You can book "
                + "appointments, receive digital tokens and follow your live queue from this portal.");
        assertThat(saved.getLink()).isEqualTo("/patient");
        assertThat(saved.getEntityType()).isEqualTo("USER");
        assertThat(saved.getEntityId()).isEqualTo("40");
        assertThat(saved.getDedupeKey()).isNull();
        assertThat(saved.isRead()).isFalse();
        assertThat(saved.getReadAt()).isNull();
    }

    @Test
    void appointmentBooked_notifiesPatientAndDoctorWithTokenNumber() {
        service.appointmentBooked(appointment, token());

        List<Notification> saved = savedNotifications();
        assertThat(saved).hasSize(2);

        Notification toPatient = saved.get(0);
        assertThat(toPatient.getUser()).isSameAs(patientUser);
        assertThat(toPatient.getType()).isEqualTo(NotificationType.APPOINTMENT_BOOKED);
        assertThat(toPatient.getTitle()).isEqualTo("Appointment confirmed");
        assertThat(toPatient.getMessage()).isEqualTo("Your appointment with Dr. Vikram Mehta (Cardiology) on "
                + "Tue 15 Dec 2026 at 10:00 is confirmed. Token T-001 has been issued — open My Tokens to view "
                + "the QR pass.");
        assertThat(toPatient.getLink()).isEqualTo("/patient/appointments");
        assertThat(toPatient.getEntityType()).isEqualTo("APPOINTMENT");
        assertThat(toPatient.getEntityId()).isEqualTo("300");

        Notification toDoctor = saved.get(1);
        assertThat(toDoctor.getUser()).isSameAs(doctor.getUser());
        assertThat(toDoctor.getType()).isEqualTo(NotificationType.APPOINTMENT_BOOKED);
        assertThat(toDoctor.getTitle()).isEqualTo("New appointment booked");
        assertThat(toDoctor.getMessage()).isEqualTo("Asha Rao booked Tue 15 Dec 2026 at 10:00 with you "
                + "(Cardiology). Token T-001 issued.");
        assertThat(toDoctor.getLink()).isEqualTo("/doctor/appointments");
        assertThat(toDoctor.getEntityId()).isEqualTo("300");
    }

    @Test
    void appointmentRescheduled_sameDoctor_notifiesPatientAndDoctorOnly() {
        service.appointmentRescheduled(appointment, token(), doctor, TODAY, LocalTime.of(9, 0));

        List<Notification> saved = savedNotifications();
        assertThat(saved).hasSize(2);

        assertThat(saved.get(0).getUser()).isSameAs(patientUser);
        assertThat(saved.get(0).getType()).isEqualTo(NotificationType.APPOINTMENT_RESCHEDULED);
        assertThat(saved.get(0).getTitle()).isEqualTo("Appointment rescheduled");
        assertThat(saved.get(0).getMessage()).isEqualTo("Your appointment has been moved to Tue 15 Dec 2026 at "
                + "10:00 with Dr. Vikram Mehta (Cardiology, Kothrud Branch). New token T-001 has been issued and "
                + "the previous token is cancelled.");
        assertThat(saved.get(0).getLink()).isEqualTo("/patient/appointments");

        assertThat(saved.get(1).getUser()).isSameAs(doctor.getUser());
        assertThat(saved.get(1).getType()).isEqualTo(NotificationType.APPOINTMENT_RESCHEDULED);
        assertThat(saved.get(1).getTitle()).isEqualTo("Appointment rescheduled");
        assertThat(saved.get(1).getMessage()).isEqualTo("Asha Rao's appointment has been moved to Tue 15 Dec 2026 "
                + "at 10:00 with you. New token T-001 issued.");
        assertThat(saved.get(1).getLink()).isEqualTo("/doctor/appointments");
    }

    @Test
    void appointmentRescheduled_differentDoctor_alsoNotifiesPreviousDoctor() {
        service.appointmentRescheduled(appointment, token(), previousDoctor, TODAY, LocalTime.of(9, 0));

        List<Notification> saved = savedNotifications();
        assertThat(saved).hasSize(3);

        Notification toPreviousDoctor = saved.get(2);
        assertThat(toPreviousDoctor.getUser()).isSameAs(previousDoctorUser);
        assertThat(toPreviousDoctor.getType()).isEqualTo(NotificationType.APPOINTMENT_RESCHEDULED);
        assertThat(toPreviousDoctor.getTitle()).isEqualTo("Appointment moved to another doctor");
        assertThat(toPreviousDoctor.getMessage()).isEqualTo("Asha Rao's appointment on Tue 15 Dec 2026 at 09:00 "
                + "was moved to Dr. Vikram Mehta.");
        assertThat(toPreviousDoctor.getLink()).isEqualTo("/doctor/appointments");
    }

    @Test
    void appointmentCancelledByPatient_notifiesPatientDoctorAndEnabledReceptionists() {
        appointment.setCancellationReason("Fever");
        service.appointmentCancelled(appointment, patientUser, "PATIENT");

        List<Notification> saved = savedNotifications();
        assertThat(saved).hasSize(4);

        Notification toPatient = saved.get(0);
        assertThat(toPatient.getUser()).isSameAs(patientUser);
        assertThat(toPatient.getType()).isEqualTo(NotificationType.APPOINTMENT_CANCELLED);
        assertThat(toPatient.getTitle()).isEqualTo("Appointment cancelled");
        assertThat(toPatient.getMessage()).isEqualTo("Your appointment with Dr. Vikram Mehta on Tue 15 Dec 2026 at "
                + "10:00 was cancelled. Reason: Fever. Any active token for this visit is no longer valid.");
        assertThat(toPatient.getLink()).isEqualTo("/patient/appointments");

        Notification toDoctor = saved.get(1);
        assertThat(toDoctor.getUser()).isSameAs(doctor.getUser());
        assertThat(toDoctor.getTitle()).isEqualTo("Appointment cancelled");
        assertThat(toDoctor.getMessage()).isEqualTo("Asha Rao's appointment on Tue 15 Dec 2026 at 10:00 was "
                + "cancelled by the patient. Reason: Fever.");
        assertThat(toDoctor.getLink()).isEqualTo("/doctor/appointments");

        Notification toReception = saved.get(2);
        assertThat(toReception.getUser()).isSameAs(receptionistUser);
        assertThat(toReception.getType()).isEqualTo(NotificationType.APPOINTMENT_CANCELLED);
        assertThat(toReception.getTitle()).isEqualTo("Appointment slot released");
        assertThat(toReception.getMessage()).isEqualTo("Asha Rao cancelled their appointment with Dr. Vikram Mehta "
                + "on Tue 15 Dec 2026 at 10:00. The slot is now available for booking.");
        assertThat(toReception.getLink()).isEqualTo("/reception/appointments");

        Notification toSecondReception = saved.get(3);
        assertThat(toSecondReception.getUser()).isSameAs(secondReceptionistUser);
        assertThat(toSecondReception.getTitle()).isEqualTo("Appointment slot released");
    }

    @Test
    void appointmentCancelledByDoctor_notifiesPatientOnly() {
        appointment.setCancellationReason(null);
        service.appointmentCancelled(appointment, doctor.getUser(), "DOCTOR");

        List<Notification> saved = savedNotifications();
        assertThat(saved).hasSize(1);
        Notification toPatient = saved.get(0);
        assertThat(toPatient.getUser()).isSameAs(patientUser);
        assertThat(toPatient.getMessage()).isEqualTo("Your appointment with Dr. Vikram Mehta on Tue 15 Dec 2026 at "
                + "10:00 was cancelled. Any active token for this visit is no longer valid.");
        verify(userRepository, never()).findByRoleAndEnabledTrueOrderByFullNameAsc(any());
    }

    @Test
    void appointmentCancelledByReception_notifiesPatientAndDoctorWithoutReason() {
        User receptionist = receptionistUser;
        service.appointmentCancelled(appointment, receptionist, "RECEPTIONIST");

        List<Notification> saved = savedNotifications();
        assertThat(saved).hasSize(2);
        assertThat(saved.get(0).getUser()).isSameAs(patientUser);
        assertThat(saved.get(1).getUser()).isSameAs(doctor.getUser());
        assertThat(saved.get(1).getMessage()).isEqualTo("Asha Rao's appointment on Tue 15 Dec 2026 at 10:00 was "
                + "cancelled.");
        verify(userRepository, never()).findByRoleAndEnabledTrueOrderByFullNameAsc(any());
    }

    @Test
    void appointmentStatusChanged_notifiesPatientOnCompletedAndNoShow() {
        service.appointmentStatusChanged(appointment, AppointmentStatus.COMPLETED);
        service.appointmentStatusChanged(appointment, AppointmentStatus.NO_SHOW);
        service.appointmentStatusChanged(appointment, AppointmentStatus.CANCELLED);
        service.appointmentStatusChanged(appointment, AppointmentStatus.BOOKED);

        List<Notification> saved = savedNotifications();
        assertThat(saved).hasSize(2);

        assertThat(saved.get(0).getType()).isEqualTo(NotificationType.APPOINTMENT_COMPLETED);
        assertThat(saved.get(0).getTitle()).isEqualTo("Visit completed");
        assertThat(saved.get(0).getMessage()).isEqualTo("Your appointment with Dr. Vikram Mehta on Tue 15 Dec 2026 "
                + "at 10:00 is marked completed. Thank you for visiting Sunrise Hospital.");
        assertThat(saved.get(0).getLink()).isEqualTo("/patient/appointments");

        assertThat(saved.get(1).getType()).isEqualTo(NotificationType.APPOINTMENT_NO_SHOW);
        assertThat(saved.get(1).getTitle()).isEqualTo("Appointment marked no-show");
        assertThat(saved.get(1).getMessage()).isEqualTo("Your appointment with Dr. Vikram Mehta on Tue 15 Dec 2026 "
                + "at 10:00 was marked as a no-show. Please contact the hospital reception if you think this is a "
                + "mistake.");
    }

    @Test
    void walkInTokenIssued_notifiesPatient() {
        service.walkInTokenIssued(token());

        Notification saved = savedNotifications().get(0);
        assertThat(saved.getUser()).isSameAs(patientUser);
        assertThat(saved.getType()).isEqualTo(NotificationType.TOKEN_ISSUED);
        assertThat(saved.getTitle()).isEqualTo("Walk-in token issued — T-001");
        assertThat(saved.getMessage()).isEqualTo("Walk-in token T-001 for Dr. Vikram Mehta (Cardiology) was issued "
                + "on Tue 15 Dec 2026 and you are checked in. Please wait until your token is called.");
        assertThat(saved.getLink()).isEqualTo("/patient/tokens");
        assertThat(saved.getEntityType()).isEqualTo("QUEUE_TOKEN");
        assertThat(saved.getEntityId()).isEqualTo("500");
    }

    @Test
    void kioskCheckIn_notifiesPatientAndReceptionists() {
        service.tokenCheckedIn(token(), CheckInMethod.KIOSK_QR);

        List<Notification> saved = savedNotifications();
        assertThat(saved).hasSize(3);

        Notification toPatient = saved.get(0);
        assertThat(toPatient.getUser()).isSameAs(patientUser);
        assertThat(toPatient.getType()).isEqualTo(NotificationType.TOKEN_CHECKED_IN);
        assertThat(toPatient.getTitle()).isEqualTo("Checked in — T-001");
        assertThat(toPatient.getMessage()).isEqualTo("Token T-001 for Dr. Vikram Mehta (Cardiology) is checked in "
                + "at the self-service kiosk. Please wait in the waiting area until your token is called.");
        assertThat(toPatient.getLink()).isEqualTo("/patient/tokens");
        assertThat(toPatient.getEntityId()).isEqualTo("500");

        Notification toReception = saved.get(1);
        assertThat(toReception.getUser()).isSameAs(receptionistUser);
        assertThat(toReception.getType()).isEqualTo(NotificationType.KIOSK_CHECK_IN);
        assertThat(toReception.getTitle()).isEqualTo("Kiosk check-in");
        assertThat(toReception.getMessage()).isEqualTo("Asha Rao checked in at the kiosk with token T-001 for "
                + "Dr. Vikram Mehta on Tue 15 Dec 2026.");
        assertThat(toReception.getLink()).isEqualTo("/reception/queue");
        assertThat(toReception.getEntityId()).isEqualTo("500");

        assertThat(saved.get(2).getUser()).isSameAs(secondReceptionistUser);
        assertThat(saved.get(2).getType()).isEqualTo(NotificationType.KIOSK_CHECK_IN);
    }

    @Test
    void receptionCheckIn_notifiesPatientOnlyWithMethodPhrase() {
        service.tokenCheckedIn(token(), CheckInMethod.RECEPTION_QR);
        service.tokenCheckedIn(token(), CheckInMethod.RECEPTION_MANUAL);

        List<Notification> saved = savedNotifications();
        assertThat(saved).hasSize(2);
        assertThat(saved.get(0).getMessage()).isEqualTo("Token T-001 for Dr. Vikram Mehta (Cardiology) is checked "
                + "in by reception (QR verified). Please wait in the waiting area until your token is called.");
        assertThat(saved.get(1).getMessage()).isEqualTo("Token T-001 for Dr. Vikram Mehta (Cardiology) is checked "
                + "in by reception. Please wait in the waiting area until your token is called.");
        verify(userRepository, never()).findByRoleAndEnabledTrueOrderByFullNameAsc(any());
    }

    @Test
    void queueTokenCalled_recalled_andSkipped_notifyPatient() {
        service.queueTokenCalled(token());
        service.queueTokenRecalled(token());
        service.queueTokenSkipped(token(), "Patient not present");

        List<Notification> saved = savedNotifications();
        assertThat(saved).hasSize(3);

        assertThat(saved.get(0).getType()).isEqualTo(NotificationType.TOKEN_CALLED);
        assertThat(saved.get(0).getTitle()).isEqualTo("Your token has been called — T-001");
        assertThat(saved.get(0).getMessage()).isEqualTo("Token T-001 is being called now for Dr. Vikram Mehta "
                + "(Cardiology). Please proceed to the doctor's room.");
        assertThat(saved.get(0).getLink()).isEqualTo("/patient/tokens");

        assertThat(saved.get(1).getType()).isEqualTo(NotificationType.TOKEN_RECALLED);
        assertThat(saved.get(1).getTitle()).isEqualTo("Token recalled — T-001");
        assertThat(saved.get(1).getMessage()).isEqualTo("Your token T-001 is being recalled (call #2) for "
                + "Dr. Vikram Mehta (Cardiology). Please proceed to the doctor's room right away.");

        assertThat(saved.get(2).getType()).isEqualTo(NotificationType.TOKEN_SKIPPED);
        assertThat(saved.get(2).getTitle()).isEqualTo("Token skipped — T-001");
        assertThat(saved.get(2).getMessage()).isEqualTo("Token T-001 for Dr. Vikram Mehta was skipped: Patient not "
                + "present. Please contact the reception desk if you are still waiting.");
    }

    @Test
    void consultationStarted_andCompleted_notifyPatient() {
        service.consultationStarted(token());
        service.consultationCompleted(token());

        List<Notification> saved = savedNotifications();
        assertThat(saved).hasSize(2);

        assertThat(saved.get(0).getType()).isEqualTo(NotificationType.CONSULTATION_STARTED);
        assertThat(saved.get(0).getTitle()).isEqualTo("Consultation started");
        assertThat(saved.get(0).getMessage()).isEqualTo("Your consultation with Dr. Vikram Mehta has started for "
                + "token T-001.");

        assertThat(saved.get(1).getType()).isEqualTo(NotificationType.CONSULTATION_COMPLETED);
        assertThat(saved.get(1).getTitle()).isEqualTo("Consultation completed");
        assertThat(saved.get(1).getMessage()).isEqualTo("Your consultation with Dr. Vikram Mehta (token T-001) is "
                + "complete. Please follow the doctor's advice and collect any prescriptions or reports from the "
                + "hospital counters.");
    }

    @Test
    void nextInLine_createsQueuedNearTurnNotificationWithDedupeKey() {
        when(notificationRepository.existsByUserIdAndDedupeKey(40L, "NEAR_TURN:500")).thenReturn(false);

        service.nextInLine(token());

        Notification saved = savedNotifications().get(0);
        assertThat(saved.getUser()).isSameAs(patientUser);
        assertThat(saved.getType()).isEqualTo(NotificationType.QUEUE_NEAR_TURN);
        assertThat(saved.getTitle()).isEqualTo("You are next in line");
        assertThat(saved.getMessage()).isEqualTo("You are next for Dr. Vikram Mehta (Cardiology). Token T-001 — "
                + "please stay near the consultation room.");
        assertThat(saved.getLink()).isEqualTo("/patient/tokens");
        assertThat(saved.getEntityType()).isEqualTo("QUEUE_TOKEN");
        assertThat(saved.getEntityId()).isEqualTo("500");
        assertThat(saved.getDedupeKey()).isEqualTo("NEAR_TURN:500");
    }

    @Test
    void nextInLine_isSkippedWhenDedupeKeyAlreadyExists() {
        when(notificationRepository.existsByUserIdAndDedupeKey(40L, "NEAR_TURN:500")).thenReturn(true);

        service.nextInLine(token());

        verify(notificationRepository, never()).saveAndFlush(any(Notification.class));
    }

    @Test
    void nextInLine_swallowsUniqueConstraintRace() {
        when(notificationRepository.existsByUserIdAndDedupeKey(40L, "NEAR_TURN:500")).thenReturn(false);
        when(notificationRepository.saveAndFlush(any(Notification.class)))
                .thenThrow(new DataIntegrityViolationException("uq_notifications_dedupe"));

        service.nextInLine(token());

        verify(notificationRepository, times(1)).saveAndFlush(any(Notification.class));
    }

    @Test
    void sendAppointmentReminders_createsDedupedReminderForTomorrowsBookedAppointments() {
        Appointment first = new Appointment();
        first.setId(301L);
        first.setPatient(patient);
        first.setDoctor(doctor);
        first.setAppointmentDate(TOMORROW);
        first.setStartTime(LocalTime.of(9, 0));
        first.setEndTime(LocalTime.of(9, 20));
        first.setStatus(AppointmentStatus.BOOKED);

        when(appointmentRepository.findByAppointmentDateAndStatusOrderByStartTimeAsc(TOMORROW, AppointmentStatus.BOOKED))
                .thenReturn(List.of(first, appointment));
        when(notificationRepository.existsByUserIdAndDedupeKey(eq(40L), any())).thenReturn(false);

        int created = service.sendAppointmentReminders();

        assertThat(created).isEqualTo(2);
        List<Notification> saved = savedNotifications();
        assertThat(saved).hasSize(2);

        Notification reminder = saved.get(0);
        assertThat(reminder.getUser()).isSameAs(patientUser);
        assertThat(reminder.getType()).isEqualTo(NotificationType.APPOINTMENT_REMINDER);
        assertThat(reminder.getTitle()).isEqualTo("Appointment reminder");
        assertThat(reminder.getMessage()).isEqualTo("Reminder: your appointment with Dr. Vikram Mehta (Cardiology, "
                + "Kothrud Branch) is tomorrow, Wed 16 Dec 2026 at 09:00. Please carry your token QR pass and check "
                + "in on time.");
        assertThat(reminder.getLink()).isEqualTo("/patient/appointments");
        assertThat(reminder.getEntityType()).isEqualTo("APPOINTMENT");
        assertThat(reminder.getEntityId()).isEqualTo("301");
        assertThat(reminder.getDedupeKey()).isEqualTo("APPOINTMENT_REMINDER:301:2026-12-16");

        verify(notificationRepository).existsByUserIdAndDedupeKey(40L, "APPOINTMENT_REMINDER:301:2026-12-16");
        verify(notificationRepository).existsByUserIdAndDedupeKey(40L, "APPOINTMENT_REMINDER:300:2026-12-16");
    }

    @Test
    void sendAppointmentReminders_isIdempotentWhenAlreadySent() {
        when(appointmentRepository.findByAppointmentDateAndStatusOrderByStartTimeAsc(TOMORROW, AppointmentStatus.BOOKED))
                .thenReturn(List.of(appointment));
        when(notificationRepository.existsByUserIdAndDedupeKey(40L, "APPOINTMENT_REMINDER:300:2026-12-16"))
                .thenReturn(true);

        int created = service.sendAppointmentReminders();

        assertThat(created).isZero();
        verify(notificationRepository, never()).saveAndFlush(any(Notification.class));
    }

    @Test
    void sendAppointmentReminders_returnsZeroWhenNoBookedAppointmentsTomorrow() {
        when(appointmentRepository.findByAppointmentDateAndStatusOrderByStartTimeAsc(TOMORROW, AppointmentStatus.BOOKED))
                .thenReturn(List.of());

        assertThat(service.sendAppointmentReminders()).isZero();
        verify(notificationRepository, never()).saveAndFlush(any(Notification.class));
    }

    @Test
    void create_truncatesOverlongMessageToColumnLimit() {
        String longName = "Dr. " + "Vikram ".repeat(100);
        doctor.getUser().setFullName(longName);

        service.queueTokenCalled(token());

        Notification saved = savedNotifications().get(0);
        assertThat(saved.getMessage()).hasSize(600);
        assertThat(saved.getTitle()).isEqualTo("Your token has been called — T-001");
    }

    @Test
    void create_skipsRecipientlessNotification() {
        appointment.getPatient().setUser(null);

        service.appointmentStatusChanged(appointment, AppointmentStatus.NO_SHOW);

        verify(notificationRepository, never()).saveAndFlush(any(Notification.class));
    }

    @Test
    void notificationTypeCoversExpectedCategories() {
        assertThat(NotificationType.WELCOME.category()).isEqualTo("ACCOUNT");
        assertThat(NotificationType.APPOINTMENT_BOOKED.category()).isEqualTo("APPOINTMENT");
        assertThat(NotificationType.TOKEN_CHECKED_IN.category()).isEqualTo("TOKEN");
        assertThat(NotificationType.QUEUE_NEAR_TURN.category()).isEqualTo("QUEUE");
        assertThat(NotificationType.CONSULTATION_STARTED.category()).isEqualTo("CONSULTATION");
        assertThat(NotificationType.SERVICE_TOKEN_ISSUED.category()).isEqualTo("SERVICE");
        assertThat(NotificationType.SERVICE_TOKEN_COMPLETED.category()).isEqualTo("SERVICE");
        assertThat(NotificationType.values()).hasSize(22);
    }

    // ---- Service queue notifications (Phase 8) ----

    private ServiceToken serviceToken(ServiceType type) {
        ServiceQueue queue = new ServiceQueue();
        queue.setId(12L);
        queue.setServiceType(type);
        queue.setName(type == ServiceType.LABORATORY ? "Central Laboratory - Sample Collection" : "Main Pharmacy Counter");
        queue.setCode(type == ServiceType.LABORATORY ? "LAB-1" : "PHARM-1");
        queue.setBranch(branch);

        ServiceToken token = new ServiceToken();
        token.setId(700L);
        token.setQueue(queue);
        token.setTokenDate(TODAY);
        token.setSequenceNumber(1);
        token.setTokenNumber(type.tokenPrefix() + "-001");
        token.setPatient(patient);
        token.setDoctor(doctor);
        token.setServiceName(type == ServiceType.LABORATORY ? "Complete Blood Count" : "Paracetamol 650mg");
        token.setStatus(ServiceTokenStatus.WAITING);
        return token;
    }

    @Test
    void serviceTokenIssued_notifiesPatientWithQueueAndDoctor() {
        service.serviceTokenIssued(serviceToken(ServiceType.LABORATORY));

        Notification saved = savedNotifications().get(0);
        assertThat(saved.getUser()).isSameAs(patientUser);
        assertThat(saved.getType()).isEqualTo(NotificationType.SERVICE_TOKEN_ISSUED);
        assertThat(saved.getTitle()).isEqualTo("Laboratory token issued — L-001");
        assertThat(saved.getMessage()).contains("laboratory service token L-001");
        assertThat(saved.getMessage()).contains("Complete Blood Count");
        assertThat(saved.getMessage()).contains("Central Laboratory - Sample Collection");
        assertThat(saved.getMessage()).contains("Kothrud Branch, Sunrise Hospital");
        assertThat(saved.getMessage()).contains("by Dr. Vikram Mehta");
        assertThat(saved.getMessage()).contains("15 Dec 2026");
        assertThat(saved.getLink()).isEqualTo("/patient/service-tokens");
        assertThat(saved.getEntityType()).isEqualTo("SERVICE_TOKEN");
        assertThat(saved.getEntityId()).isEqualTo("700");
    }

    @Test
    void serviceTokenCalled_notifiesPatientToProceed() {
        ServiceToken token = serviceToken(ServiceType.PHARMACY);
        token.setStatus(ServiceTokenStatus.CALLED);
        token.setCallCount(1);

        service.serviceTokenCalled(token);

        Notification saved = savedNotifications().get(0);
        assertThat(saved.getType()).isEqualTo(NotificationType.SERVICE_TOKEN_CALLED);
        assertThat(saved.getTitle()).isEqualTo("Pharmacy token called — P-001");
        assertThat(saved.getMessage()).contains("Token P-001 is being called now");
        assertThat(saved.getMessage()).contains("Paracetamol 650mg");
        assertThat(saved.getMessage()).contains("Main Pharmacy Counter (Kothrud Branch)");
    }

    @Test
    void serviceTokenRecalled_includesCallCount() {
        ServiceToken token = serviceToken(ServiceType.LABORATORY);
        token.setCallCount(2);

        service.serviceTokenRecalled(token);

        Notification saved = savedNotifications().get(0);
        assertThat(saved.getType()).isEqualTo(NotificationType.SERVICE_TOKEN_RECALLED);
        assertThat(saved.getTitle()).isEqualTo("Laboratory token recalled — L-001");
        assertThat(saved.getMessage()).contains("recalled (call #2)");
    }

    @Test
    void serviceTokenSkipped_includesReason() {
        service.serviceTokenSkipped(serviceToken(ServiceType.LABORATORY), "Patient did not respond when called");

        Notification saved = savedNotifications().get(0);
        assertThat(saved.getType()).isEqualTo(NotificationType.SERVICE_TOKEN_SKIPPED);
        assertThat(saved.getTitle()).isEqualTo("Laboratory token skipped — L-001");
        assertThat(saved.getMessage()).contains("was skipped: Patient did not respond when called");
    }

    @Test
    void serviceTokenCompleted_usesTypeSpecificNextStep() {
        ServiceToken lab = serviceToken(ServiceType.LABORATORY);
        lab.setStatus(ServiceTokenStatus.COMPLETED);
        service.serviceTokenCompleted(lab);
        Notification labNotification = savedNotifications().get(0);
        assertThat(labNotification.getType()).isEqualTo(NotificationType.SERVICE_TOKEN_COMPLETED);
        assertThat(labNotification.getTitle()).isEqualTo("Laboratory service completed");
        assertThat(labNotification.getMessage()).contains("laboratory service for Complete Blood Count");
        assertThat(labNotification.getMessage()).contains("Please collect your reports from the counter.");

        ServiceToken pharmacy = serviceToken(ServiceType.PHARMACY);
        pharmacy.setStatus(ServiceTokenStatus.COMPLETED);
        service.serviceTokenCompleted(pharmacy);
        Notification pharmacyNotification = savedNotifications().get(1);
        assertThat(pharmacyNotification.getTitle()).isEqualTo("Pharmacy service completed");
        assertThat(pharmacyNotification.getMessage()).contains("Please collect your medicines at the counter.");
    }

    @Test
    void serviceTokenCancelled_includesReason() {
        ServiceToken token = serviceToken(ServiceType.PHARMACY);
        token.setStatus(ServiceTokenStatus.CANCELLED);

        service.serviceTokenCancelled(token, "Cancelled at the counter");

        Notification saved = savedNotifications().get(0);
        assertThat(saved.getType()).isEqualTo(NotificationType.SERVICE_TOKEN_CANCELLED);
        assertThat(saved.getTitle()).isEqualTo("Pharmacy token cancelled — P-001");
        assertThat(saved.getMessage()).contains("was cancelled: Cancelled at the counter");
    }

    @Test
    void serviceTokenNotificationSkipsWhenPatientUserMissing() {
        ServiceToken token = serviceToken(ServiceType.LABORATORY);
        patient.setUser(null);

        service.serviceTokenCalled(token);

        verify(notificationRepository, never()).saveAndFlush(any(Notification.class));
    }
}
