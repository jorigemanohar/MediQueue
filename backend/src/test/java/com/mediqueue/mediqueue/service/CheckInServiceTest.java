package com.mediqueue.mediqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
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
import org.springframework.test.util.ReflectionTestUtils;

import com.mediqueue.mediqueue.dto.CheckInResponse;
import com.mediqueue.mediqueue.dto.KioskCheckInResponse;
import com.mediqueue.mediqueue.dto.QrCheckInRequest;
import com.mediqueue.mediqueue.entity.Appointment;
import com.mediqueue.mediqueue.entity.AppointmentStatus;
import com.mediqueue.mediqueue.entity.Branch;
import com.mediqueue.mediqueue.entity.CheckIn;
import com.mediqueue.mediqueue.entity.CheckInMethod;
import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.Doctor;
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
import com.mediqueue.mediqueue.repository.QueueTokenRepository;
import com.mediqueue.mediqueue.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CheckInServiceTest {

    private static final String IP = "127.0.0.1";
    private static final String RECEPTION_EMAIL = "ravi.reception@mediqueue.test";
    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    // Tuesday 15 Dec 2026, 10:00 IST
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-15T04:30:00Z"), ZONE);
    private static final Instant NOW = Instant.parse("2026-12-15T04:30:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);
    private static final Long TOKEN_ID = 500L;
    private static final Long DOCTOR_ID = 4L;
    private static final Long PATIENT_ID = 5L;
    private static final String VALID_QR = "MQ1.500.secret.signature";

    @Mock
    private QueueTokenRepository tokenRepository;

    @Mock
    private CheckInRepository checkInRepository;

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

    private CheckInService service;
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
        service = new CheckInService(tokenRepository, checkInRepository, userRepository, qrCodeService,
                auditService, queueService, notificationService, FIXED_CLOCK);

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
        patientUser.setEmail("asha.rao@example.com");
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
        appointment.setId(300L);
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setAppointmentDate(TODAY);
        appointment.setStartTime(LocalTime.of(10, 0));
        appointment.setEndTime(LocalTime.of(10, 20));
        appointment.setStatus(AppointmentStatus.BOOKED);

        lenient().when(userRepository.findByEmailIgnoreCase(RECEPTION_EMAIL)).thenReturn(Optional.of(receptionUser));
        lenient().when(checkInRepository.saveAndFlush(any(CheckIn.class))).thenAnswer(invocation -> {
            CheckIn saved = invocation.getArgument(0);
            if (saved.getId() == null) {
                saved.setId(900L);
            }
            return saved;
        });
        lenient().when(tokenRepository.saveAndFlush(any(QueueToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private QueueToken token(TokenStatus status, LocalDate tokenDate) {
        QueueToken token = new QueueToken();
        token.setId(TOKEN_ID);
        token.setSequenceNumber(1);
        token.setTokenNumber("T-001");
        token.setTokenDate(tokenDate);
        token.setSource(TokenSource.APPOINTMENT);
        token.setAppointment(appointment);
        token.setPatient(patient);
        token.setDoctor(doctor);
        token.setStatus(status);
        return token;
    }

    // ---- reception QR check-in ----

    @Test
    void checkInByReceptionQr_checksInWaitingToken() {
        QueueToken waiting = token(TokenStatus.WAITING, TODAY);
        when(qrCodeService.parseAndVerify(VALID_QR)).thenReturn(TOKEN_ID);
        when(tokenRepository.findById(TOKEN_ID)).thenReturn(Optional.of(waiting));

        CheckInResponse response = service.checkInByReceptionQr(RECEPTION_EMAIL,
                new QrCheckInRequest(VALID_QR), IP);

        assertThat(response.checkInId()).isEqualTo(900L);
        assertThat(response.method()).isEqualTo(CheckInMethod.RECEPTION_QR);
        assertThat(response.checkedInAt()).isEqualTo(NOW);
        assertThat(response.checkedInByName()).isEqualTo("Ravi Reception");
        assertThat(response.message()).isEqualTo("Token T-001 verified and checked in.");
        assertThat(response.token().status()).isEqualTo(TokenStatus.CHECKED_IN);
        assertThat(response.token().checkedInAt()).isEqualTo(NOW);

        assertThat(waiting.getStatus()).isEqualTo(TokenStatus.CHECKED_IN);
        assertThat(waiting.getCheckedInAt()).isEqualTo(NOW);

        ArgumentCaptor<CheckIn> captor = ArgumentCaptor.forClass(CheckIn.class);
        verify(checkInRepository).saveAndFlush(captor.capture());
        CheckIn saved = captor.getValue();
        assertThat(saved.getToken()).isSameAs(waiting);
        assertThat(saved.getAppointment()).isSameAs(appointment);
        assertThat(saved.getPatient()).isSameAs(patient);
        assertThat(saved.getDoctor()).isSameAs(doctor);
        assertThat(saved.getMethod()).isEqualTo(CheckInMethod.RECEPTION_QR);
        assertThat(saved.getCheckedInBy()).isSameAs(receptionUser);
        assertThat(saved.getCheckedInAt()).isEqualTo(NOW);

        verify(tokenRepository).saveAndFlush(waiting);
        verify(auditService).record(eq(receptionUser), eq("TOKEN_CHECKED_IN"), eq("QUEUE_TOKEN"),
                eq(String.valueOf(TOKEN_ID)), anyMap(), eq(IP));
    }

    @Test
    void checkInByReceptionQr_rejectsReusedQr() {
        QueueToken checkedIn = token(TokenStatus.CHECKED_IN, TODAY);
        when(qrCodeService.parseAndVerify(VALID_QR)).thenReturn(TOKEN_ID);
        when(tokenRepository.findById(TOKEN_ID)).thenReturn(Optional.of(checkedIn));

        assertThatThrownBy(() -> service.checkInByReceptionQr(RECEPTION_EMAIL,
                new QrCheckInRequest(VALID_QR), IP))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("This token has already been checked in.");

        verify(checkInRepository, never()).saveAndFlush(any(CheckIn.class));
        verify(tokenRepository, never()).saveAndFlush(any(QueueToken.class));
        verify(auditService, never()).record(any(), eq("TOKEN_CHECKED_IN"), any(), any(), anyMap(), any());
    }

    @Test
    void checkIn_rejectsTokensAlreadyInConsultationOrCompleted() {
        for (TokenStatus status : new TokenStatus[]{TokenStatus.IN_CONSULTATION, TokenStatus.COMPLETED}) {
            QueueToken token = token(status, TODAY);
            when(tokenRepository.findById(TOKEN_ID)).thenReturn(Optional.of(token));

            assertThatThrownBy(() -> service.checkInManuallyByReception(RECEPTION_EMAIL, TOKEN_ID, IP))
                    .isInstanceOf(DuplicateResourceException.class)
                    .hasMessage("This token has already been checked in.");
        }
        verify(checkInRepository, never()).saveAndFlush(any(CheckIn.class));
    }

    @Test
    void checkIn_rejectsCancelledToken() {
        when(qrCodeService.parseAndVerify(VALID_QR)).thenReturn(TOKEN_ID);
        when(tokenRepository.findById(TOKEN_ID)).thenReturn(Optional.of(token(TokenStatus.CANCELLED, TODAY)));

        assertThatThrownBy(() -> service.checkInByReceptionQr(RECEPTION_EMAIL,
                new QrCheckInRequest(VALID_QR), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("This token has been cancelled and can no longer be checked in.");
    }

    @Test
    void checkIn_rejectsNoShowAndSkippedTokens() {
        for (TokenStatus status : new TokenStatus[]{TokenStatus.NO_SHOW, TokenStatus.SKIPPED}) {
            when(tokenRepository.findById(TOKEN_ID)).thenReturn(Optional.of(token(status, TODAY)));

            assertThatThrownBy(() -> service.checkInManuallyByReception(RECEPTION_EMAIL, TOKEN_ID, IP))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessage("This token is closed and can no longer be checked in.");
        }
    }

    @Test
    void checkInByReceptionQr_rejectsInvalidQrPayload() {
        when(qrCodeService.parseAndVerify("not-a-qr"))
                .thenThrow(new BadRequestException(QrCodeService.INVALID_QR_MESSAGE));

        assertThatThrownBy(() -> service.checkInByReceptionQr(RECEPTION_EMAIL,
                new QrCheckInRequest("not-a-qr"), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage(QrCodeService.INVALID_QR_MESSAGE);

        verify(tokenRepository, never()).findById(any());
    }

    @Test
    void checkInByReceptionQr_returnsNotFoundForUnknownTokenId() {
        when(qrCodeService.parseAndVerify(VALID_QR)).thenReturn(999L);
        when(tokenRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.checkInByReceptionQr(RECEPTION_EMAIL,
                new QrCheckInRequest(VALID_QR), IP))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Token not found.");
    }

    @Test
    void checkIn_rejectsFutureTokenWithOpeningDate() {
        when(qrCodeService.parseAndVerify(VALID_QR)).thenReturn(TOKEN_ID);
        when(tokenRepository.findById(TOKEN_ID))
                .thenReturn(Optional.of(token(TokenStatus.WAITING, LocalDate.of(2026, 12, 21))));

        assertThatThrownBy(() -> service.checkInByReceptionQr(RECEPTION_EMAIL,
                new QrCheckInRequest(VALID_QR), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Check-in opens on 21 Dec 2026.");
    }

    @Test
    void checkIn_rejectsPastToken() {
        when(tokenRepository.findById(TOKEN_ID))
                .thenReturn(Optional.of(token(TokenStatus.WAITING, TODAY.minusDays(1))));

        assertThatThrownBy(() -> service.checkInManuallyByReception(RECEPTION_EMAIL, TOKEN_ID, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("The check-in window for this token has passed.");
    }

    @Test
    void checkIn_rejectsDisabledDoctor() {
        QueueToken waiting = token(TokenStatus.WAITING, TODAY);
        when(tokenRepository.findById(TOKEN_ID)).thenReturn(Optional.of(waiting));
        doctor.setEnabled(false);
        try {
            assertThatThrownBy(() -> service.checkInManuallyByReception(RECEPTION_EMAIL, TOKEN_ID, IP))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessage("This doctor is not available for check-in today.");
        } finally {
            doctor.setEnabled(true);
        }
    }

    @Test
    void checkIn_translatesUniqueConstraintViolationToAlreadyCheckedIn() {
        QueueToken waiting = token(TokenStatus.WAITING, TODAY);
        when(qrCodeService.parseAndVerify(VALID_QR)).thenReturn(TOKEN_ID);
        when(tokenRepository.findById(TOKEN_ID)).thenReturn(Optional.of(waiting));
        when(checkInRepository.saveAndFlush(any(CheckIn.class)))
                .thenThrow(new DataIntegrityViolationException("uq_check_ins_token"));

        assertThatThrownBy(() -> service.checkInByReceptionQr(RECEPTION_EMAIL,
                new QrCheckInRequest(VALID_QR), IP))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("This token has already been checked in.");

        assertThat(waiting.getStatus()).isEqualTo(TokenStatus.WAITING);
        verify(tokenRepository, never()).saveAndFlush(any(QueueToken.class));
    }

    // ---- manual and kiosk check-in ----

    @Test
    void manualCheckInByReceptionUsesManualMethod() {
        QueueToken waiting = token(TokenStatus.WAITING, TODAY);
        when(tokenRepository.findById(TOKEN_ID)).thenReturn(Optional.of(waiting));

        CheckInResponse response = service.checkInManuallyByReception(RECEPTION_EMAIL, TOKEN_ID, IP);

        assertThat(response.method()).isEqualTo(CheckInMethod.RECEPTION_MANUAL);
        assertThat(response.message()).isEqualTo("Token T-001 checked in manually.");
        assertThat(response.checkedInByName()).isEqualTo("Ravi Reception");
        assertThat(response.token().status()).isEqualTo(TokenStatus.CHECKED_IN);
        verify(checkInRepository).saveAndFlush(any(CheckIn.class));
        verify(auditService).record(eq(receptionUser), eq("TOKEN_CHECKED_IN"), eq("QUEUE_TOKEN"),
                eq(String.valueOf(TOKEN_ID)), anyMap(), eq(IP));
    }

    @Test
    void manualCheckInByReception_returnsNotFoundForMissingToken() {
        when(tokenRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.checkInManuallyByReception(RECEPTION_EMAIL, 999L, IP))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Token not found.");
    }

    @Test
    void kioskCheckIn_checksInWithoutActorAndHidesPatientIdentity() {
        QueueToken waiting = token(TokenStatus.WAITING, TODAY);
        when(qrCodeService.parseAndVerify(VALID_QR)).thenReturn(TOKEN_ID);
        when(tokenRepository.findById(TOKEN_ID)).thenReturn(Optional.of(waiting));

        KioskCheckInResponse response = service.kioskCheckIn(new QrCheckInRequest(VALID_QR), IP);

        assertThat(response.tokenNumber()).isEqualTo("T-001");
        assertThat(response.doctorName()).isEqualTo("Dr. Vikram Mehta");
        assertThat(response.departmentName()).isEqualTo("Cardiology");
        assertThat(response.branchName()).isEqualTo("Kothrud Branch");
        assertThat(response.hospitalName()).isEqualTo("Sunrise Hospital");
        assertThat(response.tokenDate()).isEqualTo(TODAY);
        assertThat(response.status()).isEqualTo(TokenStatus.CHECKED_IN);
        assertThat(response.checkedInAt()).isEqualTo(NOW);
        assertThat(response.message()).contains("Checked in successfully");

        assertThat(waiting.getStatus()).isEqualTo(TokenStatus.CHECKED_IN);
        ArgumentCaptor<CheckIn> captor = ArgumentCaptor.forClass(CheckIn.class);
        verify(checkInRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getMethod()).isEqualTo(CheckInMethod.KIOSK_QR);
        assertThat(captor.getValue().getCheckedInBy()).isNull();
        assertThat(captor.getValue().getCheckedInAt()).isEqualTo(NOW);

        verify(auditService).record(isNull(), eq("TOKEN_CHECKED_IN"), eq("QUEUE_TOKEN"),
                eq(String.valueOf(TOKEN_ID)), anyMap(), eq(IP));
    }
}
