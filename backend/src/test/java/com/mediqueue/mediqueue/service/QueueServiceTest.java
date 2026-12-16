package com.mediqueue.mediqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import com.mediqueue.mediqueue.dto.DoctorQueueView;
import com.mediqueue.mediqueue.dto.KioskQueueDoctorResponse;
import com.mediqueue.mediqueue.dto.PatientQueueView;
import com.mediqueue.mediqueue.dto.QueueBoardItem;
import com.mediqueue.mediqueue.dto.QueueSnapshot;
import com.mediqueue.mediqueue.dto.QueueEntryView;
import com.mediqueue.mediqueue.dto.ReceptionQueueBoardResponse;
import com.mediqueue.mediqueue.entity.Appointment;
import com.mediqueue.mediqueue.entity.AppointmentStatus;
import com.mediqueue.mediqueue.entity.Branch;
import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.Hospital;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.QueueEvent;
import com.mediqueue.mediqueue.entity.QueueEventType;
import com.mediqueue.mediqueue.entity.QueueToken;
import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.TokenSource;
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

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class QueueServiceTest {

    private static final String IP = "127.0.0.1";
    private static final String DOCTOR_EMAIL = "dr.vikram.mehta@mediqueue.test";
    private static final String RECEPTION_EMAIL = "ravi.reception@mediqueue.test";
    private static final String PATIENT_EMAIL = "asha.rao@example.com";
    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    // Tuesday 15 Dec 2026, 10:00 IST
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-15T04:30:00Z"), ZONE);
    private static final Instant NOW = Instant.parse("2026-12-15T04:30:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);
    private static final LocalDate YESTERDAY = LocalDate.of(2026, 12, 14);
    private static final LocalDate TOMORROW = LocalDate.of(2026, 12, 16);
    private static final Long DOCTOR_ID = 4L;
    private static final Long PATIENT_ID = 5L;
    private static final Long APPOINTMENT_ID = 300L;

    @Mock
    private QueueTokenRepository tokenRepository;

    @Mock
    private QueueEventRepository eventRepository;

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private DoctorRepository doctorRepository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

    @Mock
    private QueueBroadcastService broadcastService;

    @Mock
    private NotificationService notificationService;

    private final AtomicLong eventIds = new AtomicLong(1);
    private final List<QueueEvent> savedEvents = new ArrayList<>();

    private QueueService service;
    private Hospital hospital;
    private Branch branch;
    private Department department;
    private User doctorUser;
    private Doctor doctor;
    private User patientUser;
    private Patient patient;
    private User receptionUser;
    private Appointment appointment;

    @BeforeEach
    void setUp() {
        service = new QueueService(tokenRepository, eventRepository, appointmentRepository, doctorRepository,
                patientRepository, userRepository, auditService, broadcastService, notificationService, FIXED_CLOCK);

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

        doctorUser = new User();
        doctorUser.setId(30L);
        doctorUser.setEmail(DOCTOR_EMAIL);
        doctorUser.setFullName("Dr. Vikram Mehta");
        doctorUser.setRole(Role.DOCTOR);
        doctorUser.setEnabled(true);

        doctor = new Doctor();
        doctor.setId(DOCTOR_ID);
        doctor.setUser(doctorUser);
        doctor.setDepartment(department);
        doctor.setSpecialization("Cardiology");
        doctor.setConsultationDurationMinutes(15);
        doctor.setEnabled(true);

        patientUser = new User();
        patientUser.setId(40L);
        patientUser.setEmail(PATIENT_EMAIL);
        patientUser.setFullName("Asha Rao");
        patientUser.setPhone("9876543210");
        patientUser.setRole(Role.PATIENT);
        patientUser.setEnabled(true);

        patient = new Patient();
        ReflectionTestUtils.setField(patient, "id", PATIENT_ID);
        patient.setUser(patientUser);

        receptionUser = new User();
        receptionUser.setId(31L);
        receptionUser.setEmail(RECEPTION_EMAIL);
        receptionUser.setFullName("Ravi Reception");
        receptionUser.setRole(Role.RECEPTIONIST);
        receptionUser.setEnabled(true);

        appointment = new Appointment();
        appointment.setId(APPOINTMENT_ID);
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setAppointmentDate(TODAY);
        appointment.setStartTime(LocalTime.of(9, 0));
        appointment.setEndTime(LocalTime.of(9, 15));
        appointment.setStatus(AppointmentStatus.BOOKED);

        lenient().when(userRepository.findByEmailIgnoreCase(DOCTOR_EMAIL)).thenReturn(Optional.of(doctorUser));
        lenient().when(userRepository.findByEmailIgnoreCase(RECEPTION_EMAIL)).thenReturn(Optional.of(receptionUser));
        lenient().when(userRepository.findByEmailIgnoreCase(PATIENT_EMAIL)).thenReturn(Optional.of(patientUser));
        lenient().when(patientRepository.findByUserId(patientUser.getId())).thenReturn(Optional.of(patient));
        lenient().when(doctorRepository.findByUserId(doctorUser.getId())).thenReturn(Optional.of(doctor));
        lenient().when(doctorRepository.findById(DOCTOR_ID)).thenReturn(Optional.of(doctor));
        lenient().when(doctorRepository.findByIdForUpdate(DOCTOR_ID)).thenReturn(Optional.of(doctor));
        lenient().when(doctorRepository.findByEnabledTrueOrderByUserFullNameAsc()).thenReturn(List.of(doctor));
        lenient().when(tokenRepository.saveAndFlush(any(QueueToken.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(appointmentRepository.saveAndFlush(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(eventRepository.saveAndFlush(any(QueueEvent.class))).thenAnswer(inv -> {
            QueueEvent event = inv.getArgument(0);
            event.setId(eventIds.getAndIncrement());
            savedEvents.add(event);
            return event;
        });
        lenient().when(eventRepository.findTop20ByDoctorIdAndTokenDateOrderByCreatedAtDescIdDesc(anyLong(), any()))
                .thenReturn(List.of());
        lenient().when(eventRepository.findTopByDoctorIdAndTokenDateOrderByCreatedAtDescIdDesc(anyLong(), any()))
                .thenReturn(Optional.empty());
    }

    private QueueToken token(Long id, int sequence, TokenStatus status) {
        QueueToken token = new QueueToken();
        token.setId(id);
        token.setSequenceNumber(sequence);
        token.setTokenNumber(String.format("T-%03d", sequence));
        token.setTokenDate(TODAY);
        token.setSource(TokenSource.APPOINTMENT);
        token.setPatient(patient);
        token.setDoctor(doctor);
        token.setStatus(status);
        return token;
    }

    private QueueToken calledToken(Long id, int sequence, Instant calledAt, int callCount) {
        QueueToken token = token(id, sequence, TokenStatus.CHECKED_IN);
        token.setCheckedInAt(calledAt.minusSeconds(300));
        token.setCalledAt(calledAt);
        token.setCallCount(callCount);
        return token;
    }

    private void stubTokens(QueueToken... tokens) {
        when(tokenRepository.findByDoctorIdAndTokenDateOrderBySequenceNumberAsc(DOCTOR_ID, TODAY))
                .thenReturn(Arrays.asList(tokens));
    }

    // ---- call next ----

    @Test
    void callNextForDoctor_callsFirstCheckedInWaitingToken() {
        QueueToken waiting = token(1L, 1, TokenStatus.WAITING);
        QueueToken first = token(2L, 2, TokenStatus.CHECKED_IN);
        QueueToken second = token(3L, 3, TokenStatus.CHECKED_IN);
        stubTokens(waiting, first, second);

        DoctorQueueView view = service.callNextForDoctor(DOCTOR_EMAIL, IP);

        assertThat(first.getCalledAt()).isEqualTo(NOW);
        assertThat(first.getCallCount()).isEqualTo(1);
        assertThat(first.getStatus()).isEqualTo(TokenStatus.CHECKED_IN);

        assertThat(view.called()).isNotNull();
        assertThat(view.called().tokenNumber()).isEqualTo("T-002");
        assertThat(view.called().called()).isTrue();
        assertThat(view.waitingQueue()).extracting(QueueEntryView::tokenNumber).containsExactly("T-003");
        assertThat(view.canCallNext()).isFalse();
        assertThat(view.canRecall()).isTrue();
        assertThat(view.canSkip()).isTrue();
        assertThat(view.canStartConsultation()).isTrue();
        assertThat(view.canCompleteConsultation()).isFalse();

        QueueSnapshot snapshot = view.snapshot();
        assertThat(snapshot.type()).isEqualTo("QUEUE_UPDATED");
        assertThat(snapshot.called().tokenNumber()).isEqualTo("T-002");
        assertThat(snapshot.queue()).extracting(QueueBoardItem::tokenNumber).containsExactly("T-002", "T-003");
        assertThat(snapshot.counts().notCheckedIn()).isEqualTo(1);
        assertThat(snapshot.counts().checkedIn()).isEqualTo(2);
        assertThat(snapshot.counts().waiting()).isEqualTo(1);
        assertThat(snapshot.counts().called()).isEqualTo(1);
        assertThat(snapshot.counts().total()).isEqualTo(3);

        QueueEvent event = savedEvents.get(0);
        assertThat(event.getEventType()).isEqualTo(QueueEventType.TOKEN_CALLED);
        assertThat(event.getFromStatus()).isEqualTo(TokenStatus.CHECKED_IN);
        assertThat(event.getToStatus()).isEqualTo(TokenStatus.CHECKED_IN);
        assertThat(event.getActor()).isSameAs(doctorUser);
        assertThat(event.getActorRole()).isEqualTo("DOCTOR");
        assertThat(event.getTokenNumber()).isEqualTo("T-002");

        verify(auditService).record(eq(doctorUser), eq("QUEUE_TOKEN_CALLED"), eq("QUEUE_TOKEN"), eq("2"),
                any(), eq(IP));
        verify(broadcastService).publishAfterCommit(snapshot);
    }

    @Test
    void callNextForDoctor_withNoCheckedInPatientsIsBadRequest() {
        stubTokens(token(1L, 1, TokenStatus.WAITING));

        assertThatThrownBy(() -> service.callNextForDoctor(DOCTOR_EMAIL, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("There are no checked-in patients waiting in the queue.");
        verify(broadcastService, never()).publishAfterCommit(any());
    }

    @Test
    void callNextForDoctor_conflictWhenConsultationInProgress() {
        stubTokens(token(1L, 1, TokenStatus.IN_CONSULTATION), token(2L, 2, TokenStatus.CHECKED_IN));

        assertThatThrownBy(() -> service.callNextForDoctor(DOCTOR_EMAIL, IP))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Complete the current consultation for token T-001 before calling the next patient.");
    }

    @Test
    void callNextForDoctor_conflictWhenTokenAlreadyCalled() {
        QueueToken called = calledToken(1L, 1, NOW.minusSeconds(60), 1);
        stubTokens(called, token(2L, 2, TokenStatus.CHECKED_IN));

        assertThatThrownBy(() -> service.callNextForDoctor(DOCTOR_EMAIL, IP))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Token T-001 is already called. Start the consultation, recall or skip it first.");
    }

    @Test
    void callNextForDoctor_unavailableDoctorIsRejected() {
        doctor.setEnabled(false);
        stubTokens(token(1L, 1, TokenStatus.CHECKED_IN));

        assertThatThrownBy(() -> service.callNextForDoctor(DOCTOR_EMAIL, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("This doctor is not available for live queue actions.");
    }

    @Test
    void callNextForDoctor_missingDoctorProfileIsNotFound() {
        when(doctorRepository.findByUserId(doctorUser.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.callNextForDoctor(DOCTOR_EMAIL, IP))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Doctor profile not found.");
    }

    @Test
    void callNextForReception_usesReceptionistActor() {
        QueueToken first = token(1L, 1, TokenStatus.CHECKED_IN);
        stubTokens(first);

        DoctorQueueView view = service.callNextForReception(RECEPTION_EMAIL, DOCTOR_ID, IP);

        assertThat(view.called().tokenNumber()).isEqualTo("T-001");
        assertThat(savedEvents.get(0).getActor()).isSameAs(receptionUser);
        assertThat(savedEvents.get(0).getActorRole()).isEqualTo("RECEPTIONIST");
        verify(auditService).record(eq(receptionUser), eq("QUEUE_TOKEN_CALLED"), eq("QUEUE_TOKEN"), eq("1"),
                any(), eq(IP));
    }

    // ---- recall ----

    @Test
    void recallForDoctor_incrementsCallCountAndKeepsCalledState() {
        QueueToken called = calledToken(1L, 1, NOW.minusSeconds(120), 1);
        stubTokens(called);

        DoctorQueueView view = service.recallForDoctor(DOCTOR_EMAIL, IP);

        assertThat(called.getCalledAt()).isEqualTo(NOW);
        assertThat(called.getCallCount()).isEqualTo(2);
        assertThat(called.getStatus()).isEqualTo(TokenStatus.CHECKED_IN);
        assertThat(view.called().callCount()).isEqualTo(2);
        assertThat(view.snapshot().called().callCount()).isEqualTo(2);
        assertThat(savedEvents.get(0).getEventType()).isEqualTo(QueueEventType.TOKEN_RECALLED);
        assertThat(savedEvents.get(0).getNote()).isEqualTo("Recall #2");
        verify(auditService).record(eq(doctorUser), eq("QUEUE_TOKEN_RECALLED"), eq("QUEUE_TOKEN"), eq("1"),
                any(), eq(IP));
        verify(broadcastService).publishAfterCommit(view.snapshot());
    }

    @Test
    void recallForDoctor_withoutCalledTokenIsBadRequest() {
        stubTokens(token(1L, 1, TokenStatus.CHECKED_IN));

        assertThatThrownBy(() -> service.recallForDoctor(DOCTOR_EMAIL, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("No patient is currently called. Call the next patient first.");
    }

    // ---- skip ----

    @Test
    void skipForDoctor_defaultReasonClosesCalledToken() {
        QueueToken called = calledToken(1L, 1, NOW.minusSeconds(60), 1);
        QueueToken next = token(2L, 2, TokenStatus.CHECKED_IN);
        stubTokens(called, next);

        DoctorQueueView view = service.skipForDoctor(DOCTOR_EMAIL, null, IP);

        assertThat(called.getStatus()).isEqualTo(TokenStatus.SKIPPED);
        assertThat(called.getClosedAt()).isEqualTo(NOW);
        assertThat(called.getCloseReason()).isEqualTo("Patient did not respond when called");
        assertThat(view.called()).isNull();
        assertThat(view.waitingQueue()).extracting(QueueEntryView::tokenNumber).containsExactly("T-002");
        assertThat(view.recentlyClosed()).extracting(QueueEntryView::tokenNumber).containsExactly("T-001");
        assertThat(view.canCallNext()).isTrue();
        assertThat(view.canSkip()).isFalse();
        assertThat(view.snapshot().counts().skipped()).isEqualTo(1);
        assertThat(view.snapshot().counts().called()).isZero();
        assertThat(savedEvents.get(0).getEventType()).isEqualTo(QueueEventType.TOKEN_SKIPPED);
        assertThat(savedEvents.get(0).getFromStatus()).isEqualTo(TokenStatus.CHECKED_IN);
        assertThat(savedEvents.get(0).getToStatus()).isEqualTo(TokenStatus.SKIPPED);
        assertThat(savedEvents.get(0).getNote()).isEqualTo("Patient did not respond when called");
        verify(auditService).record(eq(doctorUser), eq("QUEUE_TOKEN_SKIPPED"), eq("QUEUE_TOKEN"), eq("1"),
                any(), eq(IP));
    }

    @Test
    void skipForDoctor_usesTrimmedCustomReasonAndTruncates() {
        QueueToken called = calledToken(1L, 1, NOW.minusSeconds(60), 1);
        stubTokens(called);

        service.skipForDoctor(DOCTOR_EMAIL, "  Patient stepped out  ", IP);
        assertThat(called.getCloseReason()).isEqualTo("Patient stepped out");

        QueueToken calledAgain = calledToken(2L, 2, NOW.minusSeconds(60), 1);
        stubTokens(calledAgain);
        String longReason = "x".repeat(250);
        service.skipForReception(RECEPTION_EMAIL, DOCTOR_ID, longReason, IP);
        assertThat(calledAgain.getCloseReason()).hasSize(200);
    }

    @Test
    void skipForDoctor_withoutCalledTokenIsBadRequest() {
        stubTokens();

        assertThatThrownBy(() -> service.skipForDoctor(DOCTOR_EMAIL, "Gone", IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("No patient is currently called. Call the next patient first.");
    }

    // ---- start consultation ----

    @Test
    void startConsultationForDoctor_transitionsCalledToken() {
        QueueToken called = calledToken(1L, 1, NOW.minusSeconds(60), 1);
        QueueToken next = token(2L, 2, TokenStatus.CHECKED_IN);
        stubTokens(called, next);

        DoctorQueueView view = service.startConsultationForDoctor(DOCTOR_EMAIL, IP);

        assertThat(called.getStatus()).isEqualTo(TokenStatus.IN_CONSULTATION);
        assertThat(called.getConsultationStartedAt()).isEqualTo(NOW);
        assertThat(view.nowServing().tokenNumber()).isEqualTo("T-001");
        assertThat(view.called()).isNull();
        assertThat(view.canCompleteConsultation()).isTrue();
        assertThat(view.canCallNext()).isFalse();
        assertThat(view.canStartConsultation()).isFalse();
        assertThat(view.snapshot().nowServing().tokenNumber()).isEqualTo("T-001");
        assertThat(view.snapshot().called()).isNull();
        assertThat(view.snapshot().counts().inConsultation()).isEqualTo(1);
        QueueEvent event = savedEvents.get(0);
        assertThat(event.getEventType()).isEqualTo(QueueEventType.CONSULTATION_STARTED);
        assertThat(event.getFromStatus()).isEqualTo(TokenStatus.CHECKED_IN);
        assertThat(event.getToStatus()).isEqualTo(TokenStatus.IN_CONSULTATION);
        verify(auditService).record(eq(doctorUser), eq("CONSULTATION_STARTED"), eq("QUEUE_TOKEN"), eq("1"),
                any(), eq(IP));
        verify(broadcastService).publishAfterCommit(view.snapshot());
    }

    @Test
    void startConsultationForDoctor_requiresCalledToken() {
        stubTokens(token(1L, 1, TokenStatus.CHECKED_IN));

        assertThatThrownBy(() -> service.startConsultationForDoctor(DOCTOR_EMAIL, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Call a patient before starting the consultation.");
    }

    @Test
    void startConsultationForDoctor_conflictWhenAlreadyInProgress() {
        stubTokens(token(1L, 1, TokenStatus.IN_CONSULTATION));

        assertThatThrownBy(() -> service.startConsultationForDoctor(DOCTOR_EMAIL, IP))
                .isInstanceOf(ConflictException.class)
                .hasMessage("A consultation is already in progress for token T-001.");
    }

    // ---- complete consultation ----

    @Test
    void completeConsultationForDoctor_completesTokenAndLinkedAppointment() {
        QueueToken inConsultation = token(1L, 1, TokenStatus.IN_CONSULTATION);
        inConsultation.setCheckedInAt(NOW.minusSeconds(900));
        inConsultation.setCalledAt(NOW.minusSeconds(600));
        inConsultation.setCallCount(1);
        inConsultation.setConsultationStartedAt(NOW.minusSeconds(600));
        inConsultation.setAppointment(appointment);
        QueueToken next = token(2L, 2, TokenStatus.CHECKED_IN);
        stubTokens(inConsultation, next);

        DoctorQueueView view = service.completeConsultationForDoctor(DOCTOR_EMAIL, IP);

        assertThat(inConsultation.getStatus()).isEqualTo(TokenStatus.COMPLETED);
        assertThat(inConsultation.getConsultationCompletedAt()).isEqualTo(NOW);
        assertThat(inConsultation.getClosedAt()).isEqualTo(NOW);
        assertThat(inConsultation.getCloseReason()).isEqualTo("Consultation completed");
        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.COMPLETED);

        assertThat(view.nowServing()).isNull();
        assertThat(view.canCallNext()).isTrue();
        assertThat(view.canCompleteConsultation()).isFalse();
        assertThat(view.recentlyClosed()).extracting(QueueEntryView::tokenNumber).containsExactly("T-001");
        assertThat(view.snapshot().nowServing()).isNull();
        assertThat(view.snapshot().counts().completed()).isEqualTo(1);
        assertThat(view.snapshot().counts().waiting()).isEqualTo(1);

        QueueEvent event = savedEvents.get(0);
        assertThat(event.getEventType()).isEqualTo(QueueEventType.CONSULTATION_COMPLETED);
        assertThat(event.getFromStatus()).isEqualTo(TokenStatus.IN_CONSULTATION);
        assertThat(event.getToStatus()).isEqualTo(TokenStatus.COMPLETED);
        verify(auditService).record(eq(doctorUser), eq("CONSULTATION_COMPLETED"), eq("QUEUE_TOKEN"), eq("1"),
                any(), eq(IP));
        verify(auditService).record(eq(doctorUser), eq("APPOINTMENT_COMPLETED"), eq("APPOINTMENT"),
                eq(String.valueOf(APPOINTMENT_ID)), any(), eq(IP));
        verify(appointmentRepository).saveAndFlush(appointment);
        verify(broadcastService).publishAfterCommit(view.snapshot());
    }

    @Test
    void completeConsultationForDoctor_leavesNonBookedAppointmentUntouched() {
        QueueToken inConsultation = token(1L, 1, TokenStatus.IN_CONSULTATION);
        inConsultation.setConsultationStartedAt(NOW.minusSeconds(300));
        appointment.setStatus(AppointmentStatus.CANCELLED);
        inConsultation.setAppointment(appointment);
        stubTokens(inConsultation);

        service.completeConsultationForDoctor(DOCTOR_EMAIL, IP);

        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.CANCELLED);
        verify(appointmentRepository, never()).saveAndFlush(any());
        verify(auditService, never()).record(any(), eq("APPOINTMENT_COMPLETED"), any(), any(), any(), any());
    }

    @Test
    void completeConsultationForDoctor_withoutConsultationIsBadRequest() {
        stubTokens(token(1L, 1, TokenStatus.CHECKED_IN));

        assertThatThrownBy(() -> service.completeConsultationForDoctor(DOCTOR_EMAIL, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("No consultation is currently in progress.");
    }

    // ---- doctor view ----

    @Test
    void getDoctorQueue_pastDateHasNoCapabilities() {
        QueueToken waiting = token(1L, 1, TokenStatus.CHECKED_IN);
        waiting.setTokenDate(YESTERDAY);
        when(tokenRepository.findByDoctorIdAndTokenDateOrderBySequenceNumberAsc(DOCTOR_ID, YESTERDAY))
                .thenReturn(List.of(waiting));

        DoctorQueueView view = service.getDoctorQueue(DOCTOR_EMAIL, YESTERDAY);

        assertThat(view.tokenDate()).isEqualTo(YESTERDAY);
        assertThat(view.canCallNext()).isFalse();
        assertThat(view.canRecall()).isFalse();
        assertThat(view.canSkip()).isFalse();
        assertThat(view.canStartConsultation()).isFalse();
        assertThat(view.canCompleteConsultation()).isFalse();
    }

    @Test
    void getDoctorQueue_buildsListsFromStoredTokensAndEvents() {
        QueueToken completed = token(1L, 1, TokenStatus.COMPLETED);
        completed.setClosedAt(NOW.minusSeconds(1800));
        QueueToken skipped = token(2L, 2, TokenStatus.SKIPPED);
        skipped.setClosedAt(NOW.minusSeconds(1200));
        QueueToken inConsultation = token(3L, 3, TokenStatus.IN_CONSULTATION);
        inConsultation.setConsultationStartedAt(NOW.minusSeconds(300));
        QueueToken waiting = token(4L, 4, TokenStatus.CHECKED_IN);
        QueueToken notCheckedIn = token(5L, 5, TokenStatus.WAITING);
        stubTokens(completed, skipped, inConsultation, waiting, notCheckedIn);

        QueueEvent event = new QueueEvent();
        event.setId(9L);
        event.setEventType(QueueEventType.CONSULTATION_STARTED);
        event.setTokenNumber("T-003");
        event.setActor(doctorUser);
        event.setActorRole("DOCTOR");
        event.setCreatedAt(NOW.minusSeconds(300));
        when(eventRepository.findTop20ByDoctorIdAndTokenDateOrderByCreatedAtDescIdDesc(DOCTOR_ID, TODAY))
                .thenReturn(List.of(event));

        DoctorQueueView view = service.getDoctorQueue(DOCTOR_EMAIL, null);

        assertThat(view.tokenDate()).isEqualTo(TODAY);
        assertThat(view.nowServing().tokenNumber()).isEqualTo("T-003");
        assertThat(view.waitingQueue()).extracting(QueueEntryView::tokenNumber).containsExactly("T-004");
        assertThat(view.notCheckedIn()).extracting(QueueEntryView::tokenNumber).containsExactly("T-005");
        assertThat(view.recentlyClosed()).extracting(QueueEntryView::tokenNumber).containsExactly("T-002", "T-001");
        assertThat(view.recentEvents()).hasSize(1);
        assertThat(view.recentEvents().get(0).eventType()).isEqualTo(QueueEventType.CONSULTATION_STARTED);
        assertThat(view.recentEvents().get(0).actorName()).isEqualTo("Dr. Vikram Mehta");
        assertThat(view.canCompleteConsultation()).isTrue();
        assertThat(view.canCallNext()).isFalse();
        assertThat(view.waitingQueue().get(0).patientName()).isEqualTo("Asha Rao");
        assertThat(view.waitingQueue().get(0).patientPhone()).isEqualTo("9876543210");
    }

    // ---- reception board ----

    @Test
    void getReceptionBoard_listsVisibleEnabledDoctors() {
        stubTokens(token(1L, 1, TokenStatus.WAITING));
        Doctor hidden = new Doctor();
        hidden.setId(99L);
        hidden.setUser(doctorUser);
        Department disabledDepartment = new Department();
        disabledDepartment.setId(77L);
        disabledDepartment.setBranch(branch);
        disabledDepartment.setName("Closed Department");
        disabledDepartment.setEnabled(false);
        hidden.setDepartment(disabledDepartment);
        hidden.setSpecialization("Cardiology");
        hidden.setEnabled(true);
        when(doctorRepository.findByEnabledTrueOrderByUserFullNameAsc()).thenReturn(List.of(doctor, hidden));

        ReceptionQueueBoardResponse board = service.getReceptionBoard(null, null);

        assertThat(board.tokenDate()).isEqualTo(TODAY);
        assertThat(board.doctors()).hasSize(1);
        assertThat(board.doctors().get(0).doctorName()).isEqualTo("Dr. Vikram Mehta");
        assertThat(board.doctors().get(0).snapshot().counts().notCheckedIn()).isEqualTo(1);
    }

    @Test
    void getReceptionBoard_singleDoctorFilterReturnsOneView() {
        stubTokens();
        ReceptionQueueBoardResponse board = service.getReceptionBoard(YESTERDAY, DOCTOR_ID);

        assertThat(board.tokenDate()).isEqualTo(YESTERDAY);
        assertThat(board.doctors()).hasSize(1);
        assertThat(board.doctors().get(0).doctorId()).isEqualTo(DOCTOR_ID);
        assertThat(board.doctors().get(0).canCallNext()).isFalse();
    }

    @Test
    void receptionActions_missingDoctorIsNotFound() {
        when(doctorRepository.findByIdForUpdate(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.callNextForReception(RECEPTION_EMAIL, 404L, IP))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Doctor not found.");
    }

    // ---- patient tracking ----

    @Test
    void getPatientQueue_checkedInReportsPatientsAheadAndEstimate() {
        QueueToken inConsultation = token(1L, 1, TokenStatus.IN_CONSULTATION);
        QueueToken called = calledToken(2L, 2, NOW.minusSeconds(30), 1);
        QueueToken own = token(3L, 3, TokenStatus.CHECKED_IN);
        QueueToken behind = token(4L, 4, TokenStatus.CHECKED_IN);
        stubTokens(inConsultation, called, own, behind);
        when(tokenRepository.findByIdAndPatientId(3L, PATIENT_ID)).thenReturn(Optional.of(own));

        PatientQueueView view = service.getPatientQueue(PATIENT_EMAIL, 3L);

        assertThat(view.tokenNumber()).isEqualTo("T-003");
        assertThat(view.inLiveQueue()).isTrue();
        assertThat(view.patientsAhead()).isEqualTo(2);
        assertThat(view.estimatedWaitMinutes()).isEqualTo(30);
        assertThat(view.averageConsultationMinutes()).isEqualTo(15);
        assertThat(view.positionLabel()).isEqualTo("2 patients ahead of you.");
        assertThat(view.snapshot().queue()).extracting(QueueBoardItem::tokenNumber).containsExactly("T-002", "T-003", "T-004");
        assertThat(view.snapshot().nowServing().tokenNumber()).isEqualTo("T-001");
    }

    @Test
    void getPatientQueue_nextInLineHasZeroPatientsAhead() {
        QueueToken own = token(1L, 1, TokenStatus.CHECKED_IN);
        QueueToken behind = token(2L, 2, TokenStatus.CHECKED_IN);
        stubTokens(own, behind);
        when(tokenRepository.findByIdAndPatientId(1L, PATIENT_ID)).thenReturn(Optional.of(own));

        PatientQueueView view = service.getPatientQueue(PATIENT_EMAIL, 1L);

        assertThat(view.patientsAhead()).isZero();
        assertThat(view.estimatedWaitMinutes()).isZero();
        assertThat(view.positionLabel()).isEqualTo("You are next in line.");
    }

    @Test
    void getPatientQueue_calledTokenShowsCalledMessage() {
        QueueToken called = calledToken(1L, 1, NOW.minusSeconds(20), 1);
        stubTokens(called);
        when(tokenRepository.findByIdAndPatientId(1L, PATIENT_ID)).thenReturn(Optional.of(called));

        PatientQueueView view = service.getPatientQueue(PATIENT_EMAIL, 1L);

        assertThat(view.patientsAhead()).isZero();
        assertThat(view.estimatedWaitMinutes()).isZero();
        assertThat(view.positionLabel()).contains("has been called");
        assertThat(view.inLiveQueue()).isTrue();
    }

    @Test
    void getPatientQueue_inConsultationShowsWithDoctorMessage() {
        QueueToken inConsultation = token(1L, 1, TokenStatus.IN_CONSULTATION);
        stubTokens(inConsultation);
        when(tokenRepository.findByIdAndPatientId(1L, PATIENT_ID)).thenReturn(Optional.of(inConsultation));

        PatientQueueView view = service.getPatientQueue(PATIENT_EMAIL, 1L);

        assertThat(view.patientsAhead()).isZero();
        assertThat(view.positionLabel()).isEqualTo("You are with the doctor now.");
    }

    @Test
    void getPatientQueue_waitingTokenGivesCheckInHint() {
        QueueToken waiting = token(1L, 1, TokenStatus.WAITING);
        stubTokens(waiting);
        when(tokenRepository.findByIdAndPatientId(1L, PATIENT_ID)).thenReturn(Optional.of(waiting));

        PatientQueueView view = service.getPatientQueue(PATIENT_EMAIL, 1L);

        assertThat(view.inLiveQueue()).isFalse();
        assertThat(view.patientsAhead()).isNull();
        assertThat(view.estimatedWaitMinutes()).isNull();
        assertThat(view.positionLabel()).startsWith("Not checked in yet.");
    }

    @Test
    void getPatientQueue_futureWaitingTokenMentionsOpeningDate() {
        QueueToken future = token(1L, 1, TokenStatus.WAITING);
        future.setTokenDate(TOMORROW);
        when(tokenRepository.findByDoctorIdAndTokenDateOrderBySequenceNumberAsc(DOCTOR_ID, TOMORROW))
                .thenReturn(List.of(future));
        when(tokenRepository.findByIdAndPatientId(1L, PATIENT_ID)).thenReturn(Optional.of(future));

        PatientQueueView view = service.getPatientQueue(PATIENT_EMAIL, 1L);

        assertThat(view.positionLabel()).isEqualTo(
                "Live queue tracking opens on 16 Dec 2026. Check in on that day to join the queue.");
        assertThat(view.inLiveQueue()).isFalse();
    }

    @Test
    void getPatientQueue_completedTokenShowsClosedMessage() {
        QueueToken completed = token(1L, 1, TokenStatus.COMPLETED);
        stubTokens(completed);
        when(tokenRepository.findByIdAndPatientId(1L, PATIENT_ID)).thenReturn(Optional.of(completed));

        PatientQueueView view = service.getPatientQueue(PATIENT_EMAIL, 1L);

        assertThat(view.inLiveQueue()).isFalse();
        assertThat(view.patientsAhead()).isNull();
        assertThat(view.positionLabel()).isEqualTo("Consultation completed.");
    }

    @Test
    void getPatientQueue_foreignTokenIsNotFound() {
        when(tokenRepository.findByIdAndPatientId(99L, PATIENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getPatientQueue(PATIENT_EMAIL, 99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Token not found.");
    }

    // ---- broadcast & public kiosk ----

    @Test
    void publishQueueUpdate_buildsPrivacySafeSnapshot() {
        QueueToken called = calledToken(2L, 2, NOW.minusSeconds(30), 1);
        stubTokens(called, token(3L, 3, TokenStatus.WAITING));

        service.publishQueueUpdate(DOCTOR_ID, TODAY);

        ArgumentCaptor<QueueSnapshot> captor = ArgumentCaptor.forClass(QueueSnapshot.class);
        verify(broadcastService).publishAfterCommit(captor.capture());
        QueueSnapshot snapshot = captor.getValue();
        assertThat(snapshot.doctorId()).isEqualTo(DOCTOR_ID);
        assertThat(snapshot.doctorName()).isEqualTo("Dr. Vikram Mehta");
        assertThat(snapshot.tokenDate()).isEqualTo(TODAY);
        assertThat(snapshot.called().tokenNumber()).isEqualTo("T-002");
        assertThat(snapshot.counts().waiting()).isZero();
        assertThat(snapshot.counts().notCheckedIn()).isEqualTo(1);

        // The broadcast contract must stay free of patient identity fields.
        assertThat(Arrays.stream(QueueSnapshot.class.getRecordComponents()).map(c -> c.getName()))
                .doesNotContain("patientName", "patientPhone", "patientId");
        assertThat(Arrays.stream(QueueBoardItem.class.getRecordComponents()).map(c -> c.getName()))
                .containsExactly("tokenNumber", "sequenceNumber", "called", "calledAt", "callCount");
    }

    @Test
    void getKioskQueue_returnsSnapshotForEnabledDoctor() {
        stubTokens(token(1L, 1, TokenStatus.CHECKED_IN));

        QueueSnapshot snapshot = service.getKioskQueue(DOCTOR_ID, null);

        assertThat(snapshot.type()).isEqualTo("QUEUE_UPDATED");
        assertThat(snapshot.tokenDate()).isEqualTo(TODAY);
        assertThat(snapshot.queue()).extracting(QueueBoardItem::tokenNumber).containsExactly("T-001");
    }

    @Test
    void getKioskQueue_hiddenDoctorIsNotFound() {
        hospital.setEnabled(false);

        assertThatThrownBy(() -> service.getKioskQueue(DOCTOR_ID, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Doctor not found.");
    }

    @Test
    void listKioskDoctors_filtersHiddenDepartments() {
        Doctor hidden = new Doctor();
        hidden.setId(99L);
        hidden.setUser(doctorUser);
        Department disabledDepartment = new Department();
        disabledDepartment.setId(77L);
        disabledDepartment.setBranch(branch);
        disabledDepartment.setName("Closed Department");
        disabledDepartment.setEnabled(false);
        hidden.setDepartment(disabledDepartment);
        hidden.setSpecialization("Cardiology");
        hidden.setEnabled(true);
        when(doctorRepository.findByEnabledTrueOrderByUserFullNameAsc()).thenReturn(List.of(doctor, hidden));

        List<KioskQueueDoctorResponse> doctors = service.listKioskDoctors();

        assertThat(doctors).hasSize(1);
        assertThat(doctors.get(0).doctorName()).isEqualTo("Dr. Vikram Mehta");
        assertThat(doctors.get(0).departmentName()).isEqualTo("Cardiology");
        assertThat(doctors.get(0).branchName()).isEqualTo("Kothrud Branch");
        assertThat(doctors.get(0).hospitalName()).isEqualTo("Sunrise Hospital");
    }
}
