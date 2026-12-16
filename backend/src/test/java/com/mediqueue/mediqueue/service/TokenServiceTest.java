package com.mediqueue.mediqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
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
import java.util.concurrent.atomic.AtomicReference;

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
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import com.mediqueue.mediqueue.dto.TokenDetailResponse;
import com.mediqueue.mediqueue.dto.TokenResponse;
import com.mediqueue.mediqueue.dto.WalkInTokenRequest;
import com.mediqueue.mediqueue.entity.Appointment;
import com.mediqueue.mediqueue.entity.AppointmentStatus;
import com.mediqueue.mediqueue.entity.Branch;
import com.mediqueue.mediqueue.entity.CheckIn;
import com.mediqueue.mediqueue.entity.CheckInMethod;
import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.DoctorSchedule;
import com.mediqueue.mediqueue.entity.Hospital;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.QueueToken;
import com.mediqueue.mediqueue.entity.Role;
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
import com.mediqueue.mediqueue.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TokenServiceTest {

    private static final String IP = "127.0.0.1";
    private static final String PATIENT_EMAIL = "asha.rao@example.com";
    private static final String RECEPTION_EMAIL = "ravi.reception@mediqueue.test";
    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    // Tuesday 15 Dec 2026, 10:00 IST
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-15T04:30:00Z"), ZONE);
    private static final Instant NOW = Instant.parse("2026-12-15T04:30:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);
    private static final LocalDate NEXT_MONDAY = LocalDate.of(2026, 12, 21);
    private static final Long DOCTOR_ID = 4L;
    private static final Long PATIENT_ID = 5L;
    private static final Long APPOINTMENT_ID = 300L;
    private static final Long TOKEN_ID = 500L;

    @Mock
    private QueueTokenRepository tokenRepository;

    @Mock
    private CheckInRepository checkInRepository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private DoctorRepository doctorRepository;

    @Mock
    private DoctorScheduleRepository scheduleRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private QrCodeService qrCodeService;

    @Mock
    private AuditService auditService;

    @Mock
    private QueueService queueService;

    @Mock
    private NotificationService notificationService;

    private final AtomicReference<CheckIn> savedCheckIn = new AtomicReference<>();

    private TokenService service;
    private Hospital hospital;
    private Branch branch;
    private Department department;
    private User doctorUser;
    private Doctor doctor;
    private User patientUser;
    private Patient patient;
    private User receptionUser;
    private Appointment appointment;
    private DoctorSchedule mondaySchedule;
    private DoctorSchedule tuesdaySchedule;

    @BeforeEach
    void setUp() {
        service = new TokenService(tokenRepository, checkInRepository, patientRepository, doctorRepository,
                scheduleRepository, userRepository, qrCodeService, auditService, queueService, notificationService,
                FIXED_CLOCK);
        savedCheckIn.set(null);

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
        doctorUser.setEmail("dr.vikram.mehta@mediqueue.test");
        doctorUser.setFullName("Dr. Vikram Mehta");
        doctorUser.setRole(Role.DOCTOR);
        doctorUser.setEnabled(true);

        doctor = new Doctor();
        doctor.setId(DOCTOR_ID);
        doctor.setUser(doctorUser);
        doctor.setDepartment(department);
        doctor.setSpecialization("Cardiology");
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
        appointment.setAppointmentDate(NEXT_MONDAY);
        appointment.setStartTime(LocalTime.of(9, 0));
        appointment.setEndTime(LocalTime.of(9, 20));
        appointment.setStatus(AppointmentStatus.BOOKED);

        mondaySchedule = schedule(10L, 1, "09:00", "11:00", 20, 3);
        tuesdaySchedule = schedule(11L, 2, "09:00", "10:00", 20, 3);

        lenient().when(userRepository.findByEmailIgnoreCase(PATIENT_EMAIL)).thenReturn(Optional.of(patientUser));
        lenient().when(userRepository.findByEmailIgnoreCase(RECEPTION_EMAIL)).thenReturn(Optional.of(receptionUser));
        lenient().when(patientRepository.findByUserId(patientUser.getId())).thenReturn(Optional.of(patient));
        lenient().when(patientRepository.findById(PATIENT_ID)).thenReturn(Optional.of(patient));
        lenient().when(doctorRepository.findByIdForUpdate(DOCTOR_ID)).thenReturn(Optional.of(doctor));
        lenient().when(doctorRepository.findById(DOCTOR_ID)).thenReturn(Optional.of(doctor));
        lenient().when(qrCodeService.payloadFor(anyLong())).thenAnswer(inv -> "MQ1." + inv.getArgument(0) + ".secret.sig");
        lenient().when(qrCodeService.toPngDataUrl(anyString())).thenReturn("data:image/png;base64,QR");
        lenient().when(tokenRepository.saveAndFlush(any(QueueToken.class))).thenAnswer(invocation -> {
            QueueToken saved = invocation.getArgument(0);
            if (saved.getId() == null) {
                saved.setId(TOKEN_ID);
            }
            return saved;
        });
        lenient().when(checkInRepository.saveAndFlush(any(CheckIn.class))).thenAnswer(invocation -> {
            CheckIn saved = invocation.getArgument(0);
            if (saved.getId() == null) {
                saved.setId(900L);
            }
            savedCheckIn.set(saved);
            return saved;
        });
        lenient().when(checkInRepository.findByTokenId(anyLong()))
                .thenAnswer(invocation -> Optional.ofNullable(savedCheckIn.get()));
    }

    private DoctorSchedule schedule(Long id, int dayOfWeek, String start, String end, int duration, int maxTokens) {
        DoctorSchedule schedule = new DoctorSchedule();
        schedule.setId(id);
        schedule.setDoctor(doctor);
        schedule.setDayOfWeek(dayOfWeek);
        schedule.setStartTime(LocalTime.parse(start));
        schedule.setEndTime(LocalTime.parse(end));
        schedule.setSlotDurationMinutes(duration);
        schedule.setMaxTokens(maxTokens);
        schedule.setEnabled(true);
        return schedule;
    }

    private QueueToken token(Long id, TokenStatus status) {
        QueueToken token = new QueueToken();
        token.setId(id);
        token.setSequenceNumber(1);
        token.setTokenNumber("T-001");
        token.setTokenDate(NEXT_MONDAY);
        token.setSource(TokenSource.APPOINTMENT);
        token.setAppointment(appointment);
        token.setPatient(patient);
        token.setDoctor(doctor);
        token.setStatus(status);
        return token;
    }

    // ---- appointment lifecycle hooks ----

    @Test
    void issueForAppointment_createsFirstWaitingToken() {
        when(tokenRepository.findTopByDoctorIdAndTokenDateOrderBySequenceNumberDesc(DOCTOR_ID, NEXT_MONDAY))
                .thenReturn(Optional.empty());

        QueueToken issued = service.issueForAppointment(appointment, patientUser, IP);

        assertThat(issued.getId()).isEqualTo(TOKEN_ID);
        assertThat(issued.getSequenceNumber()).isEqualTo(1);
        assertThat(issued.getTokenNumber()).isEqualTo("T-001");
        assertThat(issued.getTokenDate()).isEqualTo(NEXT_MONDAY);
        assertThat(issued.getSource()).isEqualTo(TokenSource.APPOINTMENT);
        assertThat(issued.getStatus()).isEqualTo(TokenStatus.WAITING);
        assertThat(issued.getAppointment()).isSameAs(appointment);
        assertThat(issued.getPatient()).isSameAs(patient);
        assertThat(issued.getDoctor()).isSameAs(doctor);
        verify(doctorRepository).findByIdForUpdate(DOCTOR_ID);
        verify(auditService).record(eq(patientUser), eq("TOKEN_ISSUED"), eq("QUEUE_TOKEN"),
                eq(String.valueOf(TOKEN_ID)), anyMap(), eq(IP));
    }

    @Test
    void issueForAppointment_incrementsDailySequencePerDoctor() {
        QueueToken previous = token(499L, TokenStatus.WAITING);
        previous.setSequenceNumber(3);
        previous.setTokenNumber("T-003");
        when(tokenRepository.findTopByDoctorIdAndTokenDateOrderBySequenceNumberDesc(DOCTOR_ID, NEXT_MONDAY))
                .thenReturn(Optional.of(previous));

        QueueToken issued = service.issueForAppointment(appointment, patientUser, IP);

        assertThat(issued.getSequenceNumber()).isEqualTo(4);
        assertThat(issued.getTokenNumber()).isEqualTo("T-004");
    }

    @Test
    void issueForAppointment_translatesUniqueConflictToConflict() {
        when(tokenRepository.findTopByDoctorIdAndTokenDateOrderBySequenceNumberDesc(DOCTOR_ID, NEXT_MONDAY))
                .thenReturn(Optional.empty());
        when(tokenRepository.saveAndFlush(any(QueueToken.class)))
                .thenThrow(new DataIntegrityViolationException("uq_queue_tokens_daily_sequence"));

        assertThatThrownBy(() -> service.issueForAppointment(appointment, patientUser, IP))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("token number conflict");

        verify(auditService, never()).record(any(), eq("TOKEN_ISSUED"), any(), any(), anyMap(), any());
    }

    @Test
    void cancelActiveForAppointment_voidsWaitingToken() {
        QueueToken waiting = token(TOKEN_ID, TokenStatus.WAITING);
        when(tokenRepository.findByAppointmentIdAndStatusNot(APPOINTMENT_ID, TokenStatus.CANCELLED))
                .thenReturn(List.of(waiting));

        service.cancelActiveForAppointment(appointment, "Appointment cancelled", patientUser, IP);

        assertThat(waiting.getStatus()).isEqualTo(TokenStatus.CANCELLED);
        assertThat(waiting.getClosedAt()).isEqualTo(NOW);
        assertThat(waiting.getCloseReason()).isEqualTo("Appointment cancelled");
        verify(tokenRepository).saveAndFlush(waiting);
        verify(auditService).record(eq(patientUser), eq("TOKEN_CANCELLED"), eq("QUEUE_TOKEN"),
                eq(String.valueOf(TOKEN_ID)), anyMap(), eq(IP));
    }

    @Test
    void cancelActiveForAppointment_truncatesLongCloseReason() {
        QueueToken waiting = token(TOKEN_ID, TokenStatus.WAITING);
        when(tokenRepository.findByAppointmentIdAndStatusNot(APPOINTMENT_ID, TokenStatus.CANCELLED))
                .thenReturn(List.of(waiting));
        String longReason = "x".repeat(260);

        service.cancelActiveForAppointment(appointment, longReason, patientUser, IP);

        assertThat(waiting.getCloseReason()).hasSize(200);
    }

    @Test
    void cancelActiveForAppointment_ignoresAlreadyClosedTokens() {
        QueueToken completed = token(TOKEN_ID, TokenStatus.COMPLETED);
        when(tokenRepository.findByAppointmentIdAndStatusNot(APPOINTMENT_ID, TokenStatus.CANCELLED))
                .thenReturn(List.of(completed));

        service.cancelActiveForAppointment(appointment, "Appointment cancelled", patientUser, IP);

        assertThat(completed.getStatus()).isEqualTo(TokenStatus.COMPLETED);
        verify(tokenRepository, never()).saveAndFlush(any(QueueToken.class));
        verify(auditService, never()).record(any(), eq("TOKEN_CANCELLED"), any(), any(), anyMap(), any());
    }

    @Test
    void syncWithAppointmentStatus_completesActiveToken() {
        QueueToken checkedIn = token(TOKEN_ID, TokenStatus.CHECKED_IN);
        when(tokenRepository.findByAppointmentIdAndStatusNot(APPOINTMENT_ID, TokenStatus.CANCELLED))
                .thenReturn(List.of(checkedIn));

        service.syncWithAppointmentStatus(appointment, AppointmentStatus.COMPLETED, doctorUser, IP);

        assertThat(checkedIn.getStatus()).isEqualTo(TokenStatus.COMPLETED);
        assertThat(checkedIn.getClosedAt()).isEqualTo(NOW);
        assertThat(checkedIn.getCloseReason()).isEqualTo("Appointment completed");
        verify(auditService).record(eq(doctorUser), eq("TOKEN_STATUS_UPDATED"), eq("QUEUE_TOKEN"),
                eq(String.valueOf(TOKEN_ID)), anyMap(), eq(IP));
    }

    @Test
    void syncWithAppointmentStatus_marksNoShow() {
        QueueToken waiting = token(TOKEN_ID, TokenStatus.WAITING);
        when(tokenRepository.findByAppointmentIdAndStatusNot(APPOINTMENT_ID, TokenStatus.CANCELLED))
                .thenReturn(List.of(waiting));

        service.syncWithAppointmentStatus(appointment, AppointmentStatus.NO_SHOW, receptionUser, IP);

        assertThat(waiting.getStatus()).isEqualTo(TokenStatus.NO_SHOW);
        assertThat(waiting.getCloseReason()).isEqualTo("Appointment marked no-show");
        assertThat(waiting.getClosedAt()).isEqualTo(NOW);
        verify(auditService).record(eq(receptionUser), eq("TOKEN_STATUS_UPDATED"), eq("QUEUE_TOKEN"),
                eq(String.valueOf(TOKEN_ID)), anyMap(), eq(IP));
    }

    // ---- patient portal ----

    @Test
    void listForPatient_mapsTokenRows() {
        QueueToken waiting = token(TOKEN_ID, TokenStatus.WAITING);
        when(tokenRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(waiting), PageRequest.of(0, 10), 1));

        Page<TokenResponse> page = service.listForPatient(PATIENT_EMAIL, "upcoming", 0, 10);

        assertThat(page.getContent()).hasSize(1);
        TokenResponse row = page.getContent().get(0);
        assertThat(row.id()).isEqualTo(TOKEN_ID);
        assertThat(row.tokenNumber()).isEqualTo("T-001");
        assertThat(row.tokenDate()).isEqualTo(NEXT_MONDAY);
        assertThat(row.source()).isEqualTo(TokenSource.APPOINTMENT);
        assertThat(row.status()).isEqualTo(TokenStatus.WAITING);
        assertThat(row.appointmentId()).isEqualTo(APPOINTMENT_ID);
        assertThat(row.appointmentDate()).isEqualTo(NEXT_MONDAY);
        assertThat(row.appointmentStartTime()).isEqualTo(LocalTime.of(9, 0));
        assertThat(row.appointmentEndTime()).isEqualTo(LocalTime.of(9, 20));
        assertThat(row.patientId()).isEqualTo(PATIENT_ID);
        assertThat(row.patientName()).isEqualTo("Asha Rao");
        assertThat(row.patientPhone()).isEqualTo("9876543210");
        assertThat(row.doctorId()).isEqualTo(DOCTOR_ID);
        assertThat(row.doctorName()).isEqualTo("Dr. Vikram Mehta");
        assertThat(row.doctorSpecialization()).isEqualTo("Cardiology");
        assertThat(row.departmentName()).isEqualTo("Cardiology");
        assertThat(row.branchName()).isEqualTo("Kothrud Branch");
        assertThat(row.hospitalName()).isEqualTo("Sunrise Hospital");
    }

    @Test
    void listForPatient_usesScopeBasedSortAndClampsPaging() {
        when(tokenRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenAnswer(invocation -> Page.empty(invocation.getArgument(1)));

        service.listForPatient(PATIENT_EMAIL, "upcoming", 0, 10);
        service.listForPatient(PATIENT_EMAIL, "past", 0, 10);
        service.listForPatient(PATIENT_EMAIL, null, -3, 500);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(tokenRepository, times(3)).findAll(any(Specification.class), captor.capture());
        List<Pageable> pageables = captor.getAllValues();

        assertThat(pageables.get(0).getSort().getOrderFor("tokenDate").getDirection()).isEqualTo(Sort.Direction.ASC);
        assertThat(pageables.get(0).getSort().getOrderFor("sequenceNumber").getDirection()).isEqualTo(Sort.Direction.ASC);
        assertThat(pageables.get(1).getSort().getOrderFor("tokenDate").getDirection()).isEqualTo(Sort.Direction.DESC);
        assertThat(pageables.get(1).getSort().getOrderFor("sequenceNumber").getDirection()).isEqualTo(Sort.Direction.DESC);
        assertThat(pageables.get(2).getPageNumber()).isZero();
        assertThat(pageables.get(2).getPageSize()).isEqualTo(100);
        assertThat(pageables.get(2).getSort().getOrderFor("tokenDate").getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void listForPatient_rejectsUnknownScope() {
        assertThatThrownBy(() -> service.listForPatient(PATIENT_EMAIL, "tomorrow", 0, 10))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Unknown scope. Use upcoming, past or all.");
    }

    @Test
    void getForPatient_returnsDetailWithQrForWaitingToken() {
        QueueToken waiting = token(TOKEN_ID, TokenStatus.WAITING);
        when(tokenRepository.findByIdAndPatientId(TOKEN_ID, PATIENT_ID)).thenReturn(Optional.of(waiting));
        when(checkInRepository.findByTokenId(TOKEN_ID)).thenReturn(Optional.empty());

        TokenDetailResponse detail = service.getForPatient(PATIENT_EMAIL, TOKEN_ID);

        assertThat(detail.token().tokenNumber()).isEqualTo("T-001");
        assertThat(detail.qrPayload()).isEqualTo("MQ1." + TOKEN_ID + ".secret.sig");
        assertThat(detail.qrImageDataUrl()).isEqualTo("data:image/png;base64,QR");
        assertThat(detail.checkIn()).isNull();
        verify(qrCodeService).payloadFor(TOKEN_ID);
    }

    @Test
    void getForPatient_hidesQrWhenTokenIsNotWaiting() {
        QueueToken completed = token(TOKEN_ID, TokenStatus.COMPLETED);
        CheckIn checkIn = new CheckIn();
        checkIn.setId(900L);
        checkIn.setToken(completed);
        checkIn.setMethod(CheckInMethod.RECEPTION_QR);
        checkIn.setCheckedInAt(Instant.parse("2026-12-21T04:00:00Z"));
        checkIn.setCheckedInBy(receptionUser);
        when(tokenRepository.findByIdAndPatientId(TOKEN_ID, PATIENT_ID)).thenReturn(Optional.of(completed));
        when(checkInRepository.findByTokenId(TOKEN_ID)).thenReturn(Optional.of(checkIn));

        TokenDetailResponse detail = service.getForPatient(PATIENT_EMAIL, TOKEN_ID);

        assertThat(detail.qrPayload()).isNull();
        assertThat(detail.qrImageDataUrl()).isNull();
        assertThat(detail.checkIn()).isNotNull();
        assertThat(detail.checkIn().method()).isEqualTo(CheckInMethod.RECEPTION_QR);
        assertThat(detail.checkIn().checkedInByName()).isEqualTo("Ravi Reception");
        verify(qrCodeService, never()).payloadFor(anyLong());
    }

    @Test
    void getForPatient_rejectsAnotherPatientsToken() {
        when(tokenRepository.findByIdAndPatientId(999L, PATIENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getForPatient(PATIENT_EMAIL, 999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Token not found.");
    }

    // ---- reception ----

    @Test
    void listForReception_usesSequenceOrderAndClampsPaging() {
        when(tokenRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenAnswer(invocation -> Page.empty(invocation.getArgument(1)));

        service.listForReception(TODAY, DOCTOR_ID, TokenStatus.WAITING, TokenSource.WALK_IN, " asha ", -5, 5000);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(tokenRepository).findAll(any(Specification.class), captor.capture());
        Pageable pageable = captor.getValue();
        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(100);
        assertThat(pageable.getSort().getOrderFor("tokenDate").getDirection()).isEqualTo(Sort.Direction.ASC);
        assertThat(pageable.getSort().getOrderFor("doctor.id").getDirection()).isEqualTo(Sort.Direction.ASC);
        assertThat(pageable.getSort().getOrderFor("sequenceNumber").getDirection()).isEqualTo(Sort.Direction.ASC);
    }

    @Test
    void getForReception_returnsNotFoundForMissingToken() {
        when(tokenRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getForReception(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Token not found.");
    }

    @Test
    void issueWalkIn_createsCheckedInTokenWithWalkInCheckIn() {
        when(scheduleRepository.findByDoctorIdAndEnabledTrueOrderByDayOfWeekAscStartTimeAsc(DOCTOR_ID))
                .thenReturn(List.of(mondaySchedule, tuesdaySchedule));
        when(tokenRepository.findTopByDoctorIdAndTokenDateOrderBySequenceNumberDesc(DOCTOR_ID, TODAY))
                .thenReturn(Optional.empty());
        when(tokenRepository.countByDoctorIdAndTokenDateAndStatusNot(DOCTOR_ID, TODAY, TokenStatus.CANCELLED))
                .thenReturn(1L);

        TokenDetailResponse detail = service.issueWalkIn(RECEPTION_EMAIL,
                new WalkInTokenRequest(PATIENT_ID, DOCTOR_ID), IP);

        assertThat(detail.token().status()).isEqualTo(TokenStatus.CHECKED_IN);
        assertThat(detail.token().source()).isEqualTo(TokenSource.WALK_IN);
        assertThat(detail.token().tokenNumber()).isEqualTo("T-001");
        assertThat(detail.token().tokenDate()).isEqualTo(TODAY);
        assertThat(detail.token().checkedInAt()).isEqualTo(NOW);
        assertThat(detail.token().appointmentId()).isNull();
        assertThat(detail.token().appointmentDate()).isNull();
        assertThat(detail.qrPayload()).isNull();
        assertThat(detail.checkIn()).isNotNull();
        assertThat(detail.checkIn().method()).isEqualTo(CheckInMethod.WALK_IN);
        assertThat(detail.checkIn().checkedInByName()).isEqualTo("Ravi Reception");

        ArgumentCaptor<CheckIn> captor = ArgumentCaptor.forClass(CheckIn.class);
        verify(checkInRepository).saveAndFlush(captor.capture());
        CheckIn saved = captor.getValue();
        assertThat(saved.getMethod()).isEqualTo(CheckInMethod.WALK_IN);
        assertThat(saved.getCheckedInBy()).isSameAs(receptionUser);
        assertThat(saved.getCheckedInAt()).isEqualTo(NOW);
        assertThat(saved.getToken().getTokenNumber()).isEqualTo("T-001");
        assertThat(saved.getPatient()).isSameAs(patient);
        assertThat(saved.getDoctor()).isSameAs(doctor);
        assertThat(saved.getAppointment()).isNull();

        verify(doctorRepository).findByIdForUpdate(DOCTOR_ID);
        verify(auditService).record(eq(receptionUser), eq("TOKEN_ISSUED"), eq("QUEUE_TOKEN"),
                eq(String.valueOf(TOKEN_ID)), anyMap(), eq(IP));
        verify(auditService).record(eq(receptionUser), eq("TOKEN_CHECKED_IN"), eq("QUEUE_TOKEN"),
                eq(String.valueOf(TOKEN_ID)), anyMap(), eq(IP));
    }

    @Test
    void issueWalkIn_rejectsDoctorWithoutConsultationHoursToday() {
        when(scheduleRepository.findByDoctorIdAndEnabledTrueOrderByDayOfWeekAscStartTimeAsc(DOCTOR_ID))
                .thenReturn(List.of(mondaySchedule));

        assertThatThrownBy(() -> service.issueWalkIn(RECEPTION_EMAIL,
                new WalkInTokenRequest(PATIENT_ID, DOCTOR_ID), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("has no consultation hours today");

        verify(tokenRepository, never()).saveAndFlush(any(QueueToken.class));
    }

    @Test
    void issueWalkIn_rejectsWhenDailyTokenLimitIsReached() {
        when(scheduleRepository.findByDoctorIdAndEnabledTrueOrderByDayOfWeekAscStartTimeAsc(DOCTOR_ID))
                .thenReturn(List.of(mondaySchedule, tuesdaySchedule));
        when(tokenRepository.countByDoctorIdAndTokenDateAndStatusNot(DOCTOR_ID, TODAY, TokenStatus.CANCELLED))
                .thenReturn(3L);

        assertThatThrownBy(() -> service.issueWalkIn(RECEPTION_EMAIL,
                new WalkInTokenRequest(PATIENT_ID, DOCTOR_ID), IP))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("token limit")
                .hasMessageContaining("3 tokens");

        verify(tokenRepository, never()).saveAndFlush(any(QueueToken.class));
    }

    @Test
    void issueWalkIn_rejectsDisabledPatientAccount() {
        patientUser.setEnabled(false);
        try {
            assertThatThrownBy(() -> service.issueWalkIn(RECEPTION_EMAIL,
                    new WalkInTokenRequest(PATIENT_ID, DOCTOR_ID), IP))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessage("This patient account is disabled and cannot receive tokens.");
        } finally {
            patientUser.setEnabled(true);
        }
    }

    @Test
    void issueWalkIn_rejectsUnknownPatientAndHiddenDoctor() {
        when(patientRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.issueWalkIn(RECEPTION_EMAIL,
                new WalkInTokenRequest(999L, DOCTOR_ID), IP))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Patient not found.");

        when(doctorRepository.findById(DOCTOR_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.issueWalkIn(RECEPTION_EMAIL,
                new WalkInTokenRequest(PATIENT_ID, DOCTOR_ID), IP))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Doctor not found.");
    }

    @Test
    void issueWalkIn_rejectsDoctorAtDisabledDepartment() {
        department.setEnabled(false);
        try {
            assertThatThrownBy(() -> service.issueWalkIn(RECEPTION_EMAIL,
                    new WalkInTokenRequest(PATIENT_ID, DOCTOR_ID), IP))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessage("Doctor not found.");
        } finally {
            department.setEnabled(true);
        }
    }

    @Test
    void issueWalkIn_usesSumOfEnabledScheduleCapacitiesForToday() {
        // Tuesday schedule: 60 minutes / 20 = 3 slots, maxTokens 3 -> capacity 3.
        when(scheduleRepository.findByDoctorIdAndEnabledTrueOrderByDayOfWeekAscStartTimeAsc(DOCTOR_ID))
                .thenReturn(List.of(tuesdaySchedule));
        when(tokenRepository.countByDoctorIdAndTokenDateAndStatusNot(DOCTOR_ID, TODAY, TokenStatus.CANCELLED))
                .thenReturn(2L);
        when(tokenRepository.findTopByDoctorIdAndTokenDateOrderBySequenceNumberDesc(DOCTOR_ID, TODAY))
                .thenReturn(Optional.empty());

        TokenDetailResponse detail = service.issueWalkIn(RECEPTION_EMAIL,
                new WalkInTokenRequest(PATIENT_ID, DOCTOR_ID), IP);

        assertThat(detail.token().tokenNumber()).isEqualTo("T-001");
        assertThat(tokenRepository.findTopByDoctorIdAndTokenDateOrderBySequenceNumberDesc(DOCTOR_ID, TODAY))
                .isNotNull();
        verify(tokenRepository).countByDoctorIdAndTokenDateAndStatusNot(DOCTOR_ID, TODAY, TokenStatus.CANCELLED);
    }
}
