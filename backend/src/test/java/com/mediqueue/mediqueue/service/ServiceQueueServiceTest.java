package com.mediqueue.mediqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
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
import org.springframework.test.util.ReflectionTestUtils;

import com.mediqueue.mediqueue.dto.PatientServiceTokenView;
import com.mediqueue.mediqueue.dto.ServiceOrderRequest;
import com.mediqueue.mediqueue.dto.ServiceQueueSnapshot;
import com.mediqueue.mediqueue.dto.ServiceQueueView;
import com.mediqueue.mediqueue.entity.Branch;
import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.Hospital;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.ServiceQueue;
import com.mediqueue.mediqueue.entity.ServiceToken;
import com.mediqueue.mediqueue.entity.ServiceTokenStatus;
import com.mediqueue.mediqueue.entity.ServiceType;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.BadRequestException;
import com.mediqueue.mediqueue.exception.ConflictException;
import com.mediqueue.mediqueue.exception.ResourceNotFoundException;
import com.mediqueue.mediqueue.repository.AppointmentRepository;
import com.mediqueue.mediqueue.repository.DoctorRepository;
import com.mediqueue.mediqueue.repository.PatientRepository;
import com.mediqueue.mediqueue.repository.ServiceQueueRepository;
import com.mediqueue.mediqueue.repository.ServiceTokenRepository;
import com.mediqueue.mediqueue.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ServiceQueueServiceTest {

    private static final String IP = "127.0.0.1";
    private static final String DOCTOR_EMAIL = "dr.vikram.mehta@mediqueue.test";
    private static final String LAB_EMAIL = "neha.lab@mediqueue.test";
    private static final String PATIENT_EMAIL = "asha.rao@example.com";
    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    // Monday 21 Dec 2026, 09:30 IST
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-21T04:00:00Z"), ZONE);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 21);

    @Mock
    private ServiceQueueRepository queueRepository;
    @Mock
    private ServiceTokenRepository tokenRepository;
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
    private ServiceQueueBroadcastService broadcastService;
    @Mock
    private NotificationService notificationService;

    private ServiceQueueService service;

    private Hospital hospital;
    private Branch branch;
    private Department department;
    private ServiceQueue labQueue;
    private User labUser;
    private User doctorUser;
    private Doctor doctor;
    private User patientUser;
    private Patient patient;

    @BeforeEach
    void setUp() {
        service = new ServiceQueueService(queueRepository, tokenRepository, appointmentRepository, doctorRepository,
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

        labQueue = new ServiceQueue();
        labQueue.setId(12L);
        labQueue.setBranch(branch);
        labQueue.setServiceType(ServiceType.LABORATORY);
        labQueue.setName("Central Laboratory - Sample Collection");
        labQueue.setCode("LAB-1");
        labQueue.setAvgServiceMinutes(8);
        labQueue.setEnabled(true);

        doctorUser = new User();
        doctorUser.setId(30L);
        doctorUser.setEmail(DOCTOR_EMAIL);
        doctorUser.setFullName("Dr. Vikram Mehta");
        doctorUser.setRole(Role.DOCTOR);
        doctorUser.setEnabled(true);

        doctor = new Doctor();
        doctor.setId(4L);
        doctor.setUser(doctorUser);
        doctor.setDepartment(department);
        doctor.setEnabled(true);

        labUser = new User();
        labUser.setId(31L);
        labUser.setEmail(LAB_EMAIL);
        labUser.setFullName("Neha Lab");
        labUser.setRole(Role.LAB_STAFF);
        labUser.setEnabled(true);

        patientUser = new User();
        patientUser.setId(40L);
        patientUser.setEmail(PATIENT_EMAIL);
        patientUser.setFullName("Asha Rao");
        patientUser.setRole(Role.PATIENT);
        patientUser.setEnabled(true);

        patient = new Patient();
        ReflectionTestUtils.setField(patient, "id", 5L);
        patient.setUser(patientUser);

        when(userRepository.findByEmailIgnoreCase(LAB_EMAIL)).thenReturn(Optional.of(labUser));
        when(userRepository.findByEmailIgnoreCase(DOCTOR_EMAIL)).thenReturn(Optional.of(doctorUser));
        when(userRepository.findByEmailIgnoreCase(PATIENT_EMAIL)).thenReturn(Optional.of(patientUser));
        when(doctorRepository.findByUserId(doctorUser.getId())).thenReturn(Optional.of(doctor));
        when(patientRepository.findByUserId(patientUser.getId())).thenReturn(Optional.of(patient));
    }

    private ServiceToken token(long id, int sequence, ServiceTokenStatus status, int callCount) {
        ServiceToken token = new ServiceToken();
        token.setId(id);
        token.setQueue(labQueue);
        token.setTokenDate(TODAY);
        token.setSequenceNumber(sequence);
        token.setTokenNumber(String.format("L-%03d", sequence));
        token.setPatient(patient);
        token.setDoctor(doctor);
        token.setServiceName("Complete Blood Count");
        token.setStatus(status);
        token.setCallCount(callCount);
        return token;
    }

    private void stubLockedQueue(List<ServiceToken> tokens) {
        when(queueRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(labQueue));
        when(queueRepository.findWithBranchById(12L)).thenReturn(Optional.of(labQueue));
        when(tokenRepository.findByQueueIdAndTokenDateOrderBySequenceNumberAsc(12L, TODAY)).thenReturn(tokens);
    }

    @Test
    void callNext_whenServiceInProgress_throwsConflictAndRecordsNothing() {
        stubLockedQueue(List.of(token(1L, 1, ServiceTokenStatus.IN_SERVICE, 1),
                token(2L, 2, ServiceTokenStatus.WAITING, 0)));

        assertThatThrownBy(() -> service.callNext(ServiceType.LABORATORY, 12L, LAB_EMAIL, IP))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Complete the current service for token L-001 before calling the next patient.");
        verify(tokenRepository, never()).saveAndFlush(any(ServiceToken.class));
        verify(notificationService, never()).serviceTokenCalled(any(ServiceToken.class));
        verify(broadcastService, never()).publishAfterCommit(any(ServiceQueueSnapshot.class));
    }

    @Test
    void callNext_whenTokenAlreadyCalled_throwsConflict() {
        stubLockedQueue(List.of(token(1L, 1, ServiceTokenStatus.CALLED, 1),
                token(2L, 2, ServiceTokenStatus.WAITING, 0)));

        assertThatThrownBy(() -> service.callNext(ServiceType.LABORATORY, 12L, LAB_EMAIL, IP))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Token L-001 is already called. Start the service, recall or skip it first.");
    }

    @Test
    void callNext_whenQueueEmpty_throwsBadRequest() {
        stubLockedQueue(List.of());

        assertThatThrownBy(() -> service.callNext(ServiceType.LABORATORY, 12L, LAB_EMAIL, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("There are no patients waiting in this queue.");
    }

    @Test
    void recall_whenNothingCalled_throwsBadRequest() {
        stubLockedQueue(List.of(token(1L, 1, ServiceTokenStatus.WAITING, 0)));

        assertThatThrownBy(() -> service.recall(ServiceType.LABORATORY, 12L, LAB_EMAIL, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("No patient is currently called. Call the next patient first.");
    }

    @Test
    void skip_usesDefaultReason_notifiesAuditsAndPublishesSnapshot() {
        ServiceToken called = token(1L, 1, ServiceTokenStatus.CALLED, 1);
        ServiceToken waiting = token(2L, 2, ServiceTokenStatus.WAITING, 0);
        stubLockedQueue(List.of(called, waiting));

        ServiceQueueView view = service.skip(ServiceType.LABORATORY, 12L, "   ", LAB_EMAIL, IP);

        assertThat(called.getStatus()).isEqualTo(ServiceTokenStatus.SKIPPED);
        assertThat(called.getCloseReason()).isEqualTo("Patient did not respond when called");
        assertThat(called.getClosedAt()).isEqualTo(Instant.parse("2026-12-21T04:00:00Z"));
        assertThat(view.called()).isNull();
        assertThat(view.waitingQueue()).hasSize(1);
        assertThat(view.canCallNext()).isTrue();
        assertThat(view.snapshot().counts().skipped()).isEqualTo(1);
        assertThat(view.snapshot().counts().waiting()).isEqualTo(1);
        assertThat(view.snapshot().called()).isNull();

        verify(tokenRepository).saveAndFlush(called);
        verify(notificationService).serviceTokenSkipped(called, "Patient did not respond when called");
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> detailsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(auditService).record(eq(labUser), eq("SERVICE_TOKEN_SKIPPED"), eq("SERVICE_TOKEN"), eq("1"),
                detailsCaptor.capture(), eq(IP));
        assertThat(detailsCaptor.getValue())
                .containsEntry("tokenNumber", "L-001")
                .containsEntry("reason", "Patient did not respond when called")
                .containsEntry("serviceType", "LABORATORY")
                .containsEntry("queueId", 12L);
        verify(broadcastService).publishAfterCommit(any(ServiceQueueSnapshot.class));
    }

    @Test
    void cancelToken_rejectsCompletedToken() {
        stubLockedQueue(List.of(token(1L, 1, ServiceTokenStatus.COMPLETED, 1)));

        assertThatThrownBy(() -> service.cancelToken(ServiceType.LABORATORY, 12L, 1L, null, LAB_EMAIL, IP))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Only waiting or called tokens can be cancelled.");
        verify(notificationService, never()).serviceTokenCancelled(any(ServiceToken.class), anyString());
    }

    @Test
    void cancelToken_unknownToken_throwsNotFound() {
        stubLockedQueue(List.of(token(1L, 1, ServiceTokenStatus.WAITING, 0)));

        assertThatThrownBy(() -> service.cancelToken(ServiceType.LABORATORY, 12L, 999L, null, LAB_EMAIL, IP))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Service token not found.");
    }

    @Test
    void getStaffQueueView_withDifferentServiceType_throwsNotFound() {
        when(queueRepository.findWithBranchById(12L)).thenReturn(Optional.of(labQueue));

        assertThatThrownBy(() -> service.getStaffQueueView(ServiceType.PHARMACY, 12L, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Service queue not found.");
    }

    @Test
    void callNext_onDisabledBranchQueue_throwsBadRequest() {
        branch.setEnabled(false);
        when(queueRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(labQueue));

        assertThatThrownBy(() -> service.callNext(ServiceType.LABORATORY, 12L, LAB_EMAIL, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("This service queue is not available for live queue actions.");
    }

    @Test
    void createServiceOrder_disabledPatient_throwsBadRequest() {
        patientUser.setEnabled(false);
        when(patientRepository.findById(5L)).thenReturn(Optional.of(patient));

        ServiceOrderRequest request = new ServiceOrderRequest(5L, ServiceType.LABORATORY, "Complete Blood Count", null);

        assertThatThrownBy(() -> service.createServiceOrder(DOCTOR_EMAIL, request, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("This patient account is disabled and cannot receive service tokens.");
        verify(tokenRepository, never()).saveAndFlush(any(ServiceToken.class));
    }

    @Test
    void createServiceOrder_patientWithoutAppointment_throwsBadRequest() {
        when(patientRepository.findById(5L)).thenReturn(Optional.of(patient));
        when(appointmentRepository.findFirstByDoctorIdAndPatientIdOrderByAppointmentDateDescStartTimeDescIdDesc(
                4L, 5L)).thenReturn(Optional.empty());

        ServiceOrderRequest request = new ServiceOrderRequest(5L, ServiceType.LABORATORY, "Complete Blood Count", null);

        assertThatThrownBy(() -> service.createServiceOrder(DOCTOR_EMAIL, request, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("You can only create service orders for patients who have an appointment with you.");
    }

    @Test
    void listPatientServiceTokens_reportsPositionEstimateAndLabels() {
        ServiceToken called = token(1L, 1, ServiceTokenStatus.CALLED, 1);
        ServiceToken waiting = token(2L, 2, ServiceTokenStatus.WAITING, 0);
        ServiceToken done = token(3L, 3, ServiceTokenStatus.COMPLETED, 1);
        done.setTokenDate(LocalDate.of(2026, 12, 18));
        when(tokenRepository.findByPatientIdOrderByCreatedAtDescIdDesc(5L)).thenReturn(List.of(waiting, called, done));
        when(tokenRepository.findByQueueIdAndTokenDateOrderBySequenceNumberAsc(12L, TODAY))
                .thenReturn(List.of(called, waiting));
        when(tokenRepository.findByQueueIdAndTokenDateOrderBySequenceNumberAsc(12L, LocalDate.of(2026, 12, 18)))
                .thenReturn(List.of(done));

        List<PatientServiceTokenView> views = service.listPatientServiceTokens(PATIENT_EMAIL);

        assertThat(views).hasSize(3);
        PatientServiceTokenView waitingView = views.get(0);
        assertThat(waitingView.tokenNumber()).isEqualTo("L-002");
        assertThat(waitingView.activeInQueue()).isTrue();
        assertThat(waitingView.patientsAhead()).isEqualTo(1);
        assertThat(waitingView.estimatedWaitMinutes()).isEqualTo(8);
        assertThat(waitingView.averageServiceMinutes()).isEqualTo(8);
        assertThat(waitingView.positionLabel()).isEqualTo("1 patient ahead of you.");
        PatientServiceTokenView calledView = views.get(1);
        assertThat(calledView.activeInQueue()).isTrue();
        assertThat(calledView.patientsAhead()).isZero();
        assertThat(calledView.positionLabel()).isEqualTo("Your token has been called. Please proceed to the counter.");
        PatientServiceTokenView doneView = views.get(2);
        assertThat(doneView.activeInQueue()).isFalse();
        assertThat(doneView.patientsAhead()).isNull();
        assertThat(doneView.positionLabel()).isEqualTo("Service completed.");
    }

    @Test
    void createServiceOrder_rejectsBranchWithoutEnabledQueue() {
        when(patientRepository.findById(5L)).thenReturn(Optional.of(patient));
        when(appointmentRepository.findFirstByDoctorIdAndPatientIdOrderByAppointmentDateDescStartTimeDescIdDesc(
                4L, 5L)).thenReturn(Optional.of(new com.mediqueue.mediqueue.entity.Appointment()));
        when(queueRepository.findEnabledByBranchAndType(2L, ServiceType.PHARMACY)).thenReturn(List.of());

        ServiceOrderRequest request = new ServiceOrderRequest(5L, ServiceType.PHARMACY, "Paracetamol 650mg", null);

        assertThatThrownBy(() -> service.createServiceOrder(DOCTOR_EMAIL, request, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("No pharmacy service queue is available at Kothrud Branch.");
        verify(auditService, never()).record(any(), anyString(), anyString(), anyString(), anyMap(), anyString());
    }
}
