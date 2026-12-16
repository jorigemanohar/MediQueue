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
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import com.mediqueue.mediqueue.dto.AppointmentBookRequest;
import com.mediqueue.mediqueue.dto.AppointmentResponse;
import com.mediqueue.mediqueue.dto.AppointmentStatusUpdateRequest;
import com.mediqueue.mediqueue.dto.CancelAppointmentRequest;
import com.mediqueue.mediqueue.dto.DoctorSlotsResponse;
import com.mediqueue.mediqueue.dto.PatientLookupResponse;
import com.mediqueue.mediqueue.dto.ReceptionAppointmentRequest;
import com.mediqueue.mediqueue.dto.RescheduleRequest;
import com.mediqueue.mediqueue.entity.Appointment;
import com.mediqueue.mediqueue.entity.AppointmentStatus;
import com.mediqueue.mediqueue.entity.Branch;
import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.DoctorSchedule;
import com.mediqueue.mediqueue.entity.Hospital;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.BadRequestException;
import com.mediqueue.mediqueue.exception.DuplicateResourceException;
import com.mediqueue.mediqueue.exception.ResourceNotFoundException;
import com.mediqueue.mediqueue.repository.AppointmentRepository;
import com.mediqueue.mediqueue.repository.DoctorRepository;
import com.mediqueue.mediqueue.repository.DoctorScheduleRepository;
import com.mediqueue.mediqueue.repository.PatientRepository;
import com.mediqueue.mediqueue.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AppointmentServiceTest {

    private static final String IP = "127.0.0.1";
    private static final String PATIENT_EMAIL = "asha.rao@example.com";
    private static final String DOCTOR_EMAIL = "dr.vikram.mehta@mediqueue.test";
    private static final String RECEPTION_EMAIL = "ravi.reception@mediqueue.test";
    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    // Tuesday 15 Dec 2026, 10:00 IST
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-15T04:30:00Z"), ZONE);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);
    private static final LocalDate NEXT_MONDAY = LocalDate.of(2026, 12, 21);

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private DoctorRepository doctorRepository;

    @Mock
    private DoctorScheduleRepository scheduleRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

    @Mock
    private TokenService tokenService;

    @Mock
    private NotificationService notificationService;

    private AppointmentService service;

    private Hospital hospital;
    private Branch branch;
    private Department department;
    private User doctorUser;
    private Doctor doctor;
    private User patientUser;
    private Patient patient;
    private User receptionUser;
    private DoctorSchedule scheduleA;
    private DoctorSchedule scheduleB;
    private DoctorSchedule scheduleTuesday;

    @BeforeEach
    void setUp() {
        service = newService(FIXED_CLOCK);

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
        doctor.setId(4L);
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
        ReflectionTestUtils.setField(patient, "id", 5L);
        patient.setUser(patientUser);

        receptionUser = new User();
        receptionUser.setId(31L);
        receptionUser.setEmail(RECEPTION_EMAIL);
        receptionUser.setFullName("Ravi Reception");
        receptionUser.setRole(Role.RECEPTIONIST);
        receptionUser.setEnabled(true);

        scheduleA = schedule(10L, doctor, 1, "09:00", "11:00", 20, 3);
        scheduleB = schedule(11L, doctor, 1, "11:00", "11:40", 20, 2);
        scheduleTuesday = schedule(12L, doctor, 2, "09:00", "10:00", 20, 3);

        lenient().when(userRepository.findByEmailIgnoreCase(PATIENT_EMAIL)).thenReturn(Optional.of(patientUser));
        lenient().when(userRepository.findByEmailIgnoreCase(DOCTOR_EMAIL)).thenReturn(Optional.of(doctorUser));
        lenient().when(userRepository.findByEmailIgnoreCase(RECEPTION_EMAIL)).thenReturn(Optional.of(receptionUser));
        lenient().when(patientRepository.findByUserId(patientUser.getId())).thenReturn(Optional.of(patient));
        lenient().when(doctorRepository.findByUserId(doctorUser.getId())).thenReturn(Optional.of(doctor));
        lenient().when(doctorRepository.findById(doctor.getId())).thenReturn(Optional.of(doctor));
        lenient().when(appointmentRepository.saveAndFlush(any(Appointment.class))).thenAnswer(invocation -> {
            Appointment saved = invocation.getArgument(0);
            if (saved.getId() == null) {
                saved.setId(100L);
            }
            return saved;
        });
    }

    private AppointmentService newService(Clock clock) {
        return new AppointmentService(appointmentRepository, patientRepository, doctorRepository,
                scheduleRepository, userRepository, auditService, tokenService, notificationService, clock);
    }

    private DoctorSchedule schedule(Long id, Doctor owner, int dayOfWeek, String start, String end,
                                   int duration, int maxTokens) {
        DoctorSchedule schedule = new DoctorSchedule();
        schedule.setId(id);
        schedule.setDoctor(owner);
        schedule.setDayOfWeek(dayOfWeek);
        schedule.setStartTime(LocalTime.parse(start));
        schedule.setEndTime(LocalTime.parse(end));
        schedule.setSlotDurationMinutes(duration);
        schedule.setMaxTokens(maxTokens);
        schedule.setEnabled(true);
        return schedule;
    }

    private Appointment appointment(Long id, AppointmentStatus status, LocalDate date, LocalTime start) {
        Appointment appointment = new Appointment();
        appointment.setId(id);
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setSchedule(scheduleA);
        appointment.setAppointmentDate(date);
        appointment.setStartTime(start);
        appointment.setEndTime(start.plusMinutes(20));
        appointment.setStatus(status);
        return appointment;
    }

    private AppointmentBookRequest patientRequest(Long scheduleId, LocalDate date, String startTime) {
        return new AppointmentBookRequest(doctor.getId(), scheduleId, date, LocalTime.parse(startTime), "Routine check");
    }

    private void stubDoctorSchedules(DoctorSchedule... schedules) {
        when(scheduleRepository.findByDoctorIdAndEnabledTrueOrderByDayOfWeekAscStartTimeAsc(doctor.getId()))
                .thenReturn(List.of(schedules));
    }

    private void stubBookedOn(LocalDate date, Appointment... booked) {
        when(appointmentRepository.findByDoctorIdAndAppointmentDateAndStatusOrderByStartTimeAsc(
                doctor.getId(), date, AppointmentStatus.BOOKED)).thenReturn(List.of(booked));
    }

    // ---- slot generation ----

    @Test
    void getDoctorSlots_marksBookedSlotsAndStopsAtTokenLimit() {
        stubDoctorSchedules(scheduleA);
        stubBookedOn(NEXT_MONDAY, appointment(1L, AppointmentStatus.BOOKED, NEXT_MONDAY, LocalTime.of(9, 20)));

        DoctorSlotsResponse response = service.getDoctorSlots(doctor.getId(), NEXT_MONDAY);

        assertThat(response.bookable()).isTrue();
        assertThat(response.message()).isNull();
        assertThat(response.dayName()).isEqualTo("Monday");
        assertThat(response.doctorName()).isEqualTo("Dr. Vikram Mehta");
        assertThat(response.schedules()).hasSize(1);

        var plan = response.schedules().get(0);
        assertThat(plan.scheduleId()).isEqualTo(10L);
        assertThat(plan.slotsPerDay()).isEqualTo(6);
        assertThat(plan.maxTokens()).isEqualTo(3);
        assertThat(plan.capacity()).isEqualTo(3);
        assertThat(plan.bookedCount()).isEqualTo(1);
        assertThat(plan.availableCount()).isEqualTo(2);
        assertThat(plan.slots()).hasSize(3);
        assertThat(plan.slots().get(0).startTime()).isEqualTo(LocalTime.of(9, 0));
        assertThat(plan.slots().get(0).endTime()).isEqualTo(LocalTime.of(9, 20));
        assertThat(plan.slots().get(0).status()).isEqualTo("AVAILABLE");
        assertThat(plan.slots().get(1).status()).isEqualTo("BOOKED");
        assertThat(plan.slots().get(2).startTime()).isEqualTo(LocalTime.of(9, 40));
        assertThat(plan.slots().get(2).status()).isEqualTo("AVAILABLE");
    }

    @Test
    void getDoctorSlots_marksPastSlotsForPastDate() {
        stubDoctorSchedules(scheduleA);
        stubBookedOn(TODAY.minusDays(1));

        DoctorSlotsResponse response = service.getDoctorSlots(doctor.getId(), TODAY.minusDays(1));

        assertThat(response.bookable()).isFalse();
        assertThat(response.message()).contains("past");
        assertThat(response.schedules().get(0).slots()).allMatch(slot -> slot.status().equals("PAST"));
        assertThat(response.schedules().get(0).availableCount()).isZero();
    }

    @Test
    void getDoctorSlots_marksTodaySlotsBeforeNowAsPast() {
        stubDoctorSchedules(scheduleTuesday);
        stubBookedOn(TODAY);

        DoctorSlotsResponse response = service.getDoctorSlots(doctor.getId(), TODAY);

        assertThat(response.dayName()).isEqualTo("Tuesday");
        assertThat(response.bookable()).isFalse();
        assertThat(response.message()).contains("No slots are available");
        assertThat(response.schedules().get(0).slots()).allMatch(slot -> slot.status().equals("PAST"));
    }

    @Test
    void getDoctorSlots_reportsWhenDoctorHasNoScheduleThatDay() {
        stubDoctorSchedules(scheduleA);
        stubBookedOn(TODAY);

        DoctorSlotsResponse response = service.getDoctorSlots(doctor.getId(), TODAY);

        assertThat(response.bookable()).isFalse();
        assertThat(response.schedules()).isEmpty();
        assertThat(response.message()).contains("no consultation hours on Tuesday");
    }

    @Test
    void getDoctorSlots_reportsWhenDateBeyondHorizon() {
        LocalDate tooFar = TODAY.plusDays(AppointmentService.BOOKING_HORIZON_DAYS + 1);
        stubDoctorSchedules(scheduleA);
        stubBookedOn(tooFar);

        DoctorSlotsResponse response = service.getDoctorSlots(doctor.getId(), tooFar);

        assertThat(response.bookable()).isFalse();
        assertThat(response.message()).contains("60 days");
    }

    @Test
    void getDoctorSlots_reportsWhenAllSlotsBooked() {
        stubDoctorSchedules(scheduleA);
        stubBookedOn(NEXT_MONDAY,
                appointment(1L, AppointmentStatus.BOOKED, NEXT_MONDAY, LocalTime.of(9, 0)),
                appointment(2L, AppointmentStatus.BOOKED, NEXT_MONDAY, LocalTime.of(9, 20)),
                appointment(3L, AppointmentStatus.BOOKED, NEXT_MONDAY, LocalTime.of(9, 40)));

        DoctorSlotsResponse response = service.getDoctorSlots(doctor.getId(), NEXT_MONDAY);

        assertThat(response.bookable()).isFalse();
        assertThat(response.message()).contains("No slots are available");
        assertThat(response.schedules().get(0).availableCount()).isZero();
        assertThat(response.schedules().get(0).bookedCount()).isEqualTo(3);
    }

    @Test
    void getDoctorSlots_hiddenDoctorReturnsNotFound() {
        doctor.setEnabled(false);
        assertThatThrownBy(() -> service.getDoctorSlots(doctor.getId(), NEXT_MONDAY))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Doctor not found.");

        doctor.setEnabled(true);
        department.setEnabled(false);
        assertThatThrownBy(() -> service.getDoctorSlots(doctor.getId(), NEXT_MONDAY))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Doctor not found.");
    }

    @Test
    void getDoctorSlots_missingDoctorReturnsNotFound() {
        when(doctorRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getDoctorSlots(999L, NEXT_MONDAY))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ---- booking ----

    @Test
    void bookForPatient_createsBookedAppointmentForValidSlot() {
        when(scheduleRepository.findById(scheduleA.getId())).thenReturn(Optional.of(scheduleA));

        AppointmentResponse response = service.bookForPatient(PATIENT_EMAIL,
                patientRequest(scheduleA.getId(), NEXT_MONDAY, "09:00"), IP);

        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.status()).isEqualTo(AppointmentStatus.BOOKED);
        assertThat(response.appointmentDate()).isEqualTo(NEXT_MONDAY);
        assertThat(response.startTime()).isEqualTo(LocalTime.of(9, 0));
        assertThat(response.endTime()).isEqualTo(LocalTime.of(9, 20));
        assertThat(response.doctorId()).isEqualTo(doctor.getId());
        assertThat(response.doctorName()).isEqualTo("Dr. Vikram Mehta");
        assertThat(response.patientId()).isEqualTo(patient.getId());
        assertThat(response.patientName()).isEqualTo("Asha Rao");
        assertThat(response.departmentName()).isEqualTo("Cardiology");
        assertThat(response.branchName()).isEqualTo("Kothrud Branch");
        assertThat(response.hospitalName()).isEqualTo("Sunrise Hospital");
        assertThat(response.reason()).isEqualTo("Routine check");

        verify(appointmentRepository).saveAndFlush(any(Appointment.class));
        verify(auditService).record(eq(patientUser), eq("APPOINTMENT_BOOKED"), eq("APPOINTMENT"),
                eq("100"), anyMap(), eq(IP));
    }

    @Test
    void bookForPatient_rejectsPastDate() {
        when(scheduleRepository.findById(scheduleA.getId())).thenReturn(Optional.of(scheduleA));

        assertThatThrownBy(() -> service.bookForPatient(PATIENT_EMAIL,
                patientRequest(scheduleA.getId(), TODAY.minusDays(1), "09:00"), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("past date");
        verify(appointmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void bookForPatient_rejectsDateBeyondHorizon() {
        when(scheduleRepository.findById(scheduleA.getId())).thenReturn(Optional.of(scheduleA));

        assertThatThrownBy(() -> service.bookForPatient(PATIENT_EMAIL,
                patientRequest(scheduleA.getId(), NEXT_MONDAY.plusWeeks(10), "09:00"), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("60 days");
    }

    @Test
    void bookForPatient_rejectsWrongWeekday() {
        when(scheduleRepository.findById(scheduleA.getId())).thenReturn(Optional.of(scheduleA));
        LocalDate tuesday = NEXT_MONDAY.plusDays(1);

        assertThatThrownBy(() -> service.bookForPatient(PATIENT_EMAIL,
                patientRequest(scheduleA.getId(), tuesday, "09:00"), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("runs on Monday");
    }

    @Test
    void bookForPatient_rejectsTimeNotOnSlotGrid() {
        when(scheduleRepository.findById(scheduleA.getId())).thenReturn(Optional.of(scheduleA));

        assertThatThrownBy(() -> service.bookForPatient(PATIENT_EMAIL,
                patientRequest(scheduleA.getId(), NEXT_MONDAY, "09:10"), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("The selected time is not an available slot for this schedule.");
    }

    @Test
    void bookForPatient_rejectsSlotBeyondTokenLimit() {
        when(scheduleRepository.findById(scheduleA.getId())).thenReturn(Optional.of(scheduleA));

        assertThatThrownBy(() -> service.bookForPatient(PATIENT_EMAIL,
                patientRequest(scheduleA.getId(), NEXT_MONDAY, "10:00"), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("The selected time is not an available slot for this schedule.");
    }

    @Test
    void bookForPatient_rejectsSlotThatAlreadyPassedToday() {
        when(scheduleRepository.findById(scheduleTuesday.getId())).thenReturn(Optional.of(scheduleTuesday));

        assertThatThrownBy(() -> service.bookForPatient(PATIENT_EMAIL,
                patientRequest(scheduleTuesday.getId(), TODAY, "09:40"), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already passed");
    }

    @Test
    void bookForPatient_rejectsDisabledSchedule() {
        scheduleA.setEnabled(false);
        when(scheduleRepository.findById(scheduleA.getId())).thenReturn(Optional.of(scheduleA));

        assertThatThrownBy(() -> service.bookForPatient(PATIENT_EMAIL,
                patientRequest(scheduleA.getId(), NEXT_MONDAY, "09:00"), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not active");
    }

    @Test
    void bookForPatient_rejectsScheduleBelongingToAnotherDoctor() {
        Doctor otherDoctor = new Doctor();
        otherDoctor.setId(99L);
        DoctorSchedule foreign = schedule(20L, otherDoctor, 1, "09:00", "11:00", 20, 3);
        when(scheduleRepository.findById(foreign.getId())).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service.bookForPatient(PATIENT_EMAIL,
                patientRequest(foreign.getId(), NEXT_MONDAY, "09:00"), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("does not belong to this doctor");
    }

    @Test
    void bookForPatient_rejectsSlotTakenByAnotherBooking() {
        when(scheduleRepository.findById(scheduleA.getId())).thenReturn(Optional.of(scheduleA));
        when(appointmentRepository.existsByDoctorIdAndAppointmentDateAndStartTimeAndStatus(
                doctor.getId(), NEXT_MONDAY, LocalTime.of(9, 0), AppointmentStatus.BOOKED)).thenReturn(true);

        assertThatThrownBy(() -> service.bookForPatient(PATIENT_EMAIL,
                patientRequest(scheduleA.getId(), NEXT_MONDAY, "09:00"), IP))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("This slot is no longer available. Please choose another slot.");
        verify(appointmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void bookForPatient_rejectsOverlappingPatientAppointment() {
        when(scheduleRepository.findById(scheduleA.getId())).thenReturn(Optional.of(scheduleA));
        when(appointmentRepository.existsByPatientIdAndAppointmentDateAndStatusAndStartTimeLessThanAndEndTimeGreaterThan(
                patient.getId(), NEXT_MONDAY, AppointmentStatus.BOOKED, LocalTime.of(9, 20), LocalTime.of(9, 0)))
                .thenReturn(true);

        assertThatThrownBy(() -> service.bookForPatient(PATIENT_EMAIL,
                patientRequest(scheduleA.getId(), NEXT_MONDAY, "09:00"), IP))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("The patient already has another appointment during this time.");
    }

    @Test
    void bookForPatientByReception_booksForSelectedPatient() {
        when(scheduleRepository.findById(scheduleA.getId())).thenReturn(Optional.of(scheduleA));
        when(patientRepository.findById(patient.getId())).thenReturn(Optional.of(patient));

        var request = new ReceptionAppointmentRequest(patient.getId(), doctor.getId(), scheduleA.getId(),
                NEXT_MONDAY, LocalTime.of(9, 20), "Booked at counter");
        AppointmentResponse response = service.bookForPatientByReception(RECEPTION_EMAIL, request, IP);

        assertThat(response.status()).isEqualTo(AppointmentStatus.BOOKED);
        assertThat(response.startTime()).isEqualTo(LocalTime.of(9, 20));
        assertThat(response.endTime()).isEqualTo(LocalTime.of(9, 40));
        assertThat(response.patientId()).isEqualTo(patient.getId());
        verify(auditService).record(eq(receptionUser), eq("APPOINTMENT_BOOKED"), eq("APPOINTMENT"),
                eq("100"), anyMap(), eq(IP));
    }

    @Test
    void bookForPatientByReception_rejectsDisabledPatientAccount() {
        patientUser.setEnabled(false);
        when(patientRepository.findById(patient.getId())).thenReturn(Optional.of(patient));
        try {
            var request = new ReceptionAppointmentRequest(patient.getId(), doctor.getId(), scheduleA.getId(),
                    NEXT_MONDAY, LocalTime.of(9, 20), null);
            assertThatThrownBy(() -> service.bookForPatientByReception(RECEPTION_EMAIL, request, IP))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("disabled");
        } finally {
            patientUser.setEnabled(true);
        }
    }

    @Test
    void bookForPatientByReception_rejectsUnknownPatient() {
        when(patientRepository.findById(555L)).thenReturn(Optional.empty());
        var request = new ReceptionAppointmentRequest(555L, doctor.getId(), scheduleA.getId(),
                NEXT_MONDAY, LocalTime.of(9, 20), null);

        assertThatThrownBy(() -> service.bookForPatientByReception(RECEPTION_EMAIL, request, IP))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Patient not found.");
    }

    // ---- reschedule ----

    @Test
    void rescheduleForPatient_movesAppointmentToNewSlot() {
        Appointment existing = appointment(50L, AppointmentStatus.BOOKED, NEXT_MONDAY, LocalTime.of(9, 0));
        when(appointmentRepository.findByIdAndPatientId(50L, patient.getId())).thenReturn(Optional.of(existing));
        when(scheduleRepository.findById(scheduleB.getId())).thenReturn(Optional.of(scheduleB));

        AppointmentResponse response = service.rescheduleForPatient(PATIENT_EMAIL, 50L,
                new RescheduleRequest(scheduleB.getId(), NEXT_MONDAY, LocalTime.of(11, 0)), IP);

        assertThat(response.scheduleId()).isEqualTo(scheduleB.getId());
        assertThat(response.startTime()).isEqualTo(LocalTime.of(11, 0));
        assertThat(response.endTime()).isEqualTo(LocalTime.of(11, 20));
        assertThat(response.status()).isEqualTo(AppointmentStatus.BOOKED);
        verify(appointmentRepository).existsByDoctorIdAndAppointmentDateAndStartTimeAndStatusAndIdNot(
                doctor.getId(), NEXT_MONDAY, LocalTime.of(11, 0), AppointmentStatus.BOOKED, 50L);
        verify(auditService).record(eq(patientUser), eq("APPOINTMENT_RESCHEDULED"), eq("APPOINTMENT"),
                eq("50"), anyMap(), eq(IP));
    }

    @Test
    void rescheduleForPatient_rejectsNonBookedAppointment() {
        Appointment existing = appointment(50L, AppointmentStatus.CANCELLED, NEXT_MONDAY, LocalTime.of(9, 0));
        when(appointmentRepository.findByIdAndPatientId(50L, patient.getId())).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.rescheduleForPatient(PATIENT_EMAIL, 50L,
                new RescheduleRequest(scheduleB.getId(), NEXT_MONDAY, LocalTime.of(11, 0)), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Only booked appointments can be rescheduled.");
    }

    @Test
    void rescheduleForPatient_rejectsPastAppointment() {
        Appointment existing = appointment(50L, AppointmentStatus.BOOKED, TODAY.minusDays(1), LocalTime.of(9, 0));
        when(appointmentRepository.findByIdAndPatientId(50L, patient.getId())).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.rescheduleForPatient(PATIENT_EMAIL, 50L,
                new RescheduleRequest(scheduleB.getId(), NEXT_MONDAY, LocalTime.of(11, 0)), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Past appointments cannot be rescheduled.");
    }

    @Test
    void rescheduleForPatient_returnsNotFoundForAnotherPatientsAppointment() {
        when(appointmentRepository.findByIdAndPatientId(77L, patient.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.rescheduleForPatient(PATIENT_EMAIL, 77L,
                new RescheduleRequest(scheduleB.getId(), NEXT_MONDAY, LocalTime.of(11, 0)), IP))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Appointment not found.");
    }

    @Test
    void rescheduleForPatient_rejectsTargetSlotTakenBySomeoneElse() {
        Appointment existing = appointment(50L, AppointmentStatus.BOOKED, NEXT_MONDAY, LocalTime.of(9, 0));
        when(appointmentRepository.findByIdAndPatientId(50L, patient.getId())).thenReturn(Optional.of(existing));
        when(scheduleRepository.findById(scheduleB.getId())).thenReturn(Optional.of(scheduleB));
        when(appointmentRepository.existsByDoctorIdAndAppointmentDateAndStartTimeAndStatusAndIdNot(
                doctor.getId(), NEXT_MONDAY, LocalTime.of(11, 0), AppointmentStatus.BOOKED, 50L)).thenReturn(true);

        assertThatThrownBy(() -> service.rescheduleForPatient(PATIENT_EMAIL, 50L,
                new RescheduleRequest(scheduleB.getId(), NEXT_MONDAY, LocalTime.of(11, 0)), IP))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("This slot is no longer available. Please choose another slot.");
    }

    // ---- cancel ----

    @Test
    void cancelForPatient_cancelsUpcomingAppointment() {
        Appointment existing = appointment(60L, AppointmentStatus.BOOKED, NEXT_MONDAY, LocalTime.of(9, 0));
        when(appointmentRepository.findByIdAndPatientId(60L, patient.getId())).thenReturn(Optional.of(existing));

        AppointmentResponse response = service.cancelForPatient(PATIENT_EMAIL, 60L,
                new CancelAppointmentRequest("  Feeling better  "), IP);

        assertThat(response.status()).isEqualTo(AppointmentStatus.CANCELLED);
        assertThat(response.cancellationReason()).isEqualTo("Feeling better");
        assertThat(response.cancelledAt()).isNotNull();
        verify(auditService).record(eq(patientUser), eq("APPOINTMENT_CANCELLED"), eq("APPOINTMENT"),
                eq("60"), anyMap(), eq(IP));
    }

    @Test
    void cancelForPatient_rejectsPastAppointment() {
        Appointment existing = appointment(60L, AppointmentStatus.BOOKED, TODAY.minusDays(1), LocalTime.of(9, 0));
        when(appointmentRepository.findByIdAndPatientId(60L, patient.getId())).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.cancelForPatient(PATIENT_EMAIL, 60L, null, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("contact the hospital reception");
    }

    @Test
    void cancelForReception_cancelsPastBookedAppointment() {
        Appointment existing = appointment(61L, AppointmentStatus.BOOKED, TODAY.minusDays(1), LocalTime.of(9, 0));
        when(appointmentRepository.findById(61L)).thenReturn(Optional.of(existing));

        AppointmentResponse response = service.cancelForReception(RECEPTION_EMAIL, 61L,
                new CancelAppointmentRequest("Patient did not arrive"), IP);

        assertThat(response.status()).isEqualTo(AppointmentStatus.CANCELLED);
        assertThat(response.cancellationReason()).isEqualTo("Patient did not arrive");
        verify(auditService).record(eq(receptionUser), eq("APPOINTMENT_CANCELLED"), eq("APPOINTMENT"),
                eq("61"), anyMap(), eq(IP));
    }

    @Test
    void cancel_rejectsAlreadyCancelledAppointment() {
        Appointment existing = appointment(62L, AppointmentStatus.CANCELLED, NEXT_MONDAY, LocalTime.of(9, 0));
        when(appointmentRepository.findById(62L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.cancelForReception(RECEPTION_EMAIL, 62L, null, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Only booked appointments can be cancelled.");
    }

    // ---- status updates ----

    @Test
    void updateStatusByDoctor_marksCompleted() {
        Appointment existing = appointment(70L, AppointmentStatus.BOOKED, TODAY, LocalTime.of(9, 0));
        when(appointmentRepository.findByIdAndDoctorId(70L, doctor.getId())).thenReturn(Optional.of(existing));

        AppointmentResponse response = service.updateStatusByDoctor(DOCTOR_EMAIL, 70L,
                new AppointmentStatusUpdateRequest(AppointmentStatus.COMPLETED), IP);

        assertThat(response.status()).isEqualTo(AppointmentStatus.COMPLETED);
        verify(auditService).record(eq(doctorUser), eq("APPOINTMENT_COMPLETED"), eq("APPOINTMENT"),
                eq("70"), anyMap(), eq(IP));
    }

    @Test
    void updateStatusByDoctor_rejectsFutureAppointment() {
        Appointment existing = appointment(71L, AppointmentStatus.BOOKED, NEXT_MONDAY, LocalTime.of(9, 0));
        when(appointmentRepository.findByIdAndDoctorId(71L, doctor.getId())).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.updateStatusByDoctor(DOCTOR_EMAIL, 71L,
                new AppointmentStatusUpdateRequest(AppointmentStatus.COMPLETED), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Future appointments cannot be marked as completed or no-show.");
    }

    @Test
    void updateStatus_rejectsStatusOtherThanCompletedOrNoShow() {
        when(appointmentRepository.findById(72L))
                .thenReturn(Optional.of(appointment(72L, AppointmentStatus.BOOKED, TODAY, LocalTime.of(9, 0))));

        assertThatThrownBy(() -> service.updateStatusByReception(RECEPTION_EMAIL, 72L,
                new AppointmentStatusUpdateRequest(AppointmentStatus.CANCELLED), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Status can only be set to COMPLETED or NO_SHOW.");

        assertThatThrownBy(() -> service.updateStatusByReception(RECEPTION_EMAIL, 72L,
                new AppointmentStatusUpdateRequest(AppointmentStatus.BOOKED), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Status can only be set to COMPLETED or NO_SHOW.");
    }

    @Test
    void updateStatusByDoctor_returnsNotFoundForAnotherDoctorsAppointment() {
        when(appointmentRepository.findByIdAndDoctorId(73L, doctor.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateStatusByDoctor(DOCTOR_EMAIL, 73L,
                new AppointmentStatusUpdateRequest(AppointmentStatus.COMPLETED), IP))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Appointment not found.");
    }

    @Test
    void updateStatusByReception_marksNoShow() {
        Appointment existing = appointment(74L, AppointmentStatus.BOOKED, TODAY.minusDays(2), LocalTime.of(9, 0));
        when(appointmentRepository.findById(74L)).thenReturn(Optional.of(existing));

        AppointmentResponse response = service.updateStatusByReception(RECEPTION_EMAIL, 74L,
                new AppointmentStatusUpdateRequest(AppointmentStatus.NO_SHOW), IP);

        assertThat(response.status()).isEqualTo(AppointmentStatus.NO_SHOW);
        verify(auditService).record(eq(receptionUser), eq("APPOINTMENT_NO_SHOW"), eq("APPOINTMENT"),
                eq("74"), anyMap(), eq(IP));
    }

    @Test
    void updateStatus_rejectsAlreadyCompletedAppointment() {
        Appointment existing = appointment(75L, AppointmentStatus.COMPLETED, TODAY, LocalTime.of(9, 0));
        when(appointmentRepository.findById(75L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.updateStatusByReception(RECEPTION_EMAIL, 75L,
                new AppointmentStatusUpdateRequest(AppointmentStatus.NO_SHOW), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Only booked appointments can be marked as completed or no-show.");
    }

    @Test
    void appointmentLifecycleKeepsTokenServiceInSync() {
        when(scheduleRepository.findById(scheduleA.getId())).thenReturn(Optional.of(scheduleA));
        when(scheduleRepository.findById(scheduleB.getId())).thenReturn(Optional.of(scheduleB));

        // Booking issues a token for the new appointment.
        service.bookForPatient(PATIENT_EMAIL, patientRequest(scheduleA.getId(), NEXT_MONDAY, "09:00"), IP);
        ArgumentCaptor<Appointment> booked = ArgumentCaptor.forClass(Appointment.class);
        verify(tokenService).issueForAppointment(booked.capture(), eq(patientUser), eq(IP));
        assertThat(booked.getValue().getAppointmentDate()).isEqualTo(NEXT_MONDAY);

        // Reschedule voids the old token and issues a fresh one for the moved slot.
        Appointment existing = appointment(50L, AppointmentStatus.BOOKED, NEXT_MONDAY, LocalTime.of(9, 0));
        when(appointmentRepository.findByIdAndPatientId(50L, patient.getId())).thenReturn(Optional.of(existing));
        service.rescheduleForPatient(PATIENT_EMAIL, 50L,
                new RescheduleRequest(scheduleB.getId(), NEXT_MONDAY, LocalTime.of(11, 0)), IP);
        verify(tokenService).cancelActiveForAppointment(eq(existing), eq("Appointment rescheduled"),
                eq(patientUser), eq(IP));
        verify(tokenService).issueForAppointment(eq(existing), eq(patientUser), eq(IP));

        // Cancel voids the active token.
        Appointment cancellable = appointment(60L, AppointmentStatus.BOOKED, NEXT_MONDAY, LocalTime.of(9, 0));
        when(appointmentRepository.findByIdAndPatientId(60L, patient.getId())).thenReturn(Optional.of(cancellable));
        service.cancelForPatient(PATIENT_EMAIL, 60L, new CancelAppointmentRequest("Unwell"), IP);
        verify(tokenService).cancelActiveForAppointment(cancellable, "Appointment cancelled", patientUser, IP);

        // Completing a visit closes its token with the matching status.
        Appointment completed = appointment(70L, AppointmentStatus.BOOKED, TODAY.minusDays(1), LocalTime.of(9, 0));
        completed.setDoctor(doctor);
        completed.setPatient(patient);
        when(appointmentRepository.findById(70L)).thenReturn(Optional.of(completed));
        service.updateStatusByReception(RECEPTION_EMAIL, 70L,
                new AppointmentStatusUpdateRequest(AppointmentStatus.COMPLETED), IP);
        verify(tokenService).syncWithAppointmentStatus(completed, AppointmentStatus.COMPLETED, receptionUser, IP);
    }

    // ---- listings ----

    @Test
    void listForPatient_usesAscendingSortForUpcomingAndDescendingOtherwise() {
        when(appointmentRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenAnswer(invocation -> {
                    Pageable pageable = invocation.getArgument(1);
                    return Page.empty(pageable);
                });

        service.listForPatient(PATIENT_EMAIL, "upcoming", 0, 10);
        service.listForPatient(PATIENT_EMAIL, "past", 0, 10);
        service.listForPatient(PATIENT_EMAIL, null, -3, 500);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(appointmentRepository, times(3)).findAll(any(Specification.class), captor.capture());
        List<Pageable> pageables = captor.getAllValues();

        assertThat(pageables.get(0).getSort().getOrderFor("appointmentDate").getDirection())
                .isEqualTo(Sort.Direction.ASC);
        assertThat(pageables.get(0).getSort().getOrderFor("startTime").getDirection())
                .isEqualTo(Sort.Direction.ASC);
        assertThat(pageables.get(1).getSort().getOrderFor("appointmentDate").getDirection())
                .isEqualTo(Sort.Direction.DESC);
        assertThat(pageables.get(2).getPageNumber()).isZero();
        assertThat(pageables.get(2).getPageSize()).isEqualTo(100);
        assertThat(pageables.get(2).getSort().getOrderFor("appointmentDate").getDirection())
                .isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void listForReception_rejectsUnknownScope() {
        assertThatThrownBy(() -> service.listForReception(null, null, null, null, null, "tomorrow", 0, 20))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Unknown scope");
    }

    @Test
    void listForDoctor_returnsNotFoundWhenProfileMissing() {
        when(doctorRepository.findByUserId(doctorUser.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.listForDoctor(DOCTOR_EMAIL, null, null, "all", 0, 20))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Doctor profile not found.");
    }

    @Test
    void lookupPatients_mapsMatchingPatients() {
        when(patientRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(patient), PageRequest.of(0, 10), 1));

        Page<PatientLookupResponse> page = service.lookupPatients("asha", 0, 10);

        assertThat(page.getTotalElements()).isEqualTo(1);
        PatientLookupResponse row = page.getContent().get(0);
        assertThat(row.patientId()).isEqualTo(patient.getId());
        assertThat(row.fullName()).isEqualTo("Asha Rao");
        assertThat(row.email()).isEqualTo(PATIENT_EMAIL);
        assertThat(row.phone()).isEqualTo("9876543210");
    }
}
