package com.mediqueue.mediqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.mediqueue.mediqueue.dto.DoctorCreateRequest;
import com.mediqueue.mediqueue.dto.DoctorResponse;
import com.mediqueue.mediqueue.dto.ScheduleRequest;
import com.mediqueue.mediqueue.dto.ScheduleResponse;
import com.mediqueue.mediqueue.entity.Branch;
import com.mediqueue.mediqueue.entity.AppointmentStatus;
import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.DoctorSchedule;
import com.mediqueue.mediqueue.entity.Hospital;
import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.BadRequestException;
import com.mediqueue.mediqueue.exception.DuplicateResourceException;
import com.mediqueue.mediqueue.exception.ResourceNotFoundException;
import com.mediqueue.mediqueue.repository.AppointmentRepository;
import com.mediqueue.mediqueue.repository.AuditLogRepository;
import com.mediqueue.mediqueue.repository.DepartmentRepository;
import com.mediqueue.mediqueue.repository.DoctorRepository;
import com.mediqueue.mediqueue.repository.DoctorScheduleRepository;
import com.mediqueue.mediqueue.repository.QueueTokenRepository;
import com.mediqueue.mediqueue.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class DoctorServiceTest {

    private static final String IP = "127.0.0.1";
    private static final String ADMIN_EMAIL = "admin@mediqueue.test";

    @Mock
    private DoctorRepository doctorRepository;

    @Mock
    private DoctorScheduleRepository scheduleRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditLogRepository auditLogRepository;

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private QueueTokenRepository queueTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuditService auditService;

    private DoctorService doctorService;
    private User admin;
    private Department department;
    private User doctorUser;
    private Doctor doctor;

    @BeforeEach
    void setUp() {
        doctorService = new DoctorService(doctorRepository, scheduleRepository, departmentRepository,
                userRepository, auditLogRepository, appointmentRepository, queueTokenRepository,
                passwordEncoder, auditService);

        admin = new User();
        admin.setId(1L);
        admin.setEmail(ADMIN_EMAIL);
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);

        Hospital hospital = new Hospital();
        hospital.setId(10L);
        hospital.setName("Sunrise Hospital");

        Branch branch = new Branch();
        branch.setId(20L);
        branch.setName("Kothrud Branch");
        branch.setHospital(hospital);

        department = new Department();
        department.setId(30L);
        department.setName("Cardiology");
        department.setBranch(branch);

        doctorUser = new User();
        doctorUser.setId(40L);
        doctorUser.setEmail("dr.mehta@mediqueue.test");
        doctorUser.setFullName("Dr. Vikram Mehta");
        doctorUser.setRole(Role.DOCTOR);
        doctorUser.setEnabled(true);

        doctor = new Doctor();
        doctor.setId(50L);
        doctor.setUser(doctorUser);
        doctor.setDepartment(department);
        doctor.setSpecialization("Cardiology");
        doctor.setExperienceYears(14);
        doctor.setConsultationFee(new BigDecimal("800.00"));
        doctor.setConsultationDurationMinutes(20);
        doctor.setEnabled(true);
    }

    private DoctorSchedule existingSchedule(Long id, int dayOfWeek, String start, String end) {
        DoctorSchedule schedule = new DoctorSchedule();
        schedule.setId(id);
        schedule.setDoctor(doctor);
        schedule.setDayOfWeek(dayOfWeek);
        schedule.setStartTime(LocalTime.parse(start));
        schedule.setEndTime(LocalTime.parse(end));
        schedule.setSlotDurationMinutes(20);
        schedule.setMaxTokens(12);
        schedule.setEnabled(true);
        return schedule;
    }

    @Test
    void createDoctorCreatesAccountProfileAndAudits() {
        when(departmentRepository.findById(30L)).thenReturn(Optional.of(department));
        when(userRepository.existsByEmailIgnoreCase("dr.new@mediqueue.test")).thenReturn(false);
        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(admin));
        when(passwordEncoder.encode("Doctor123")).thenReturn("hashed-doctor");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(41L);
            return user;
        });
        when(doctorRepository.saveAndFlush(any(Doctor.class))).thenAnswer(invocation -> {
            Doctor saved = invocation.getArgument(0);
            saved.setId(51L);
            return saved;
        });

        DoctorCreateRequest request = new DoctorCreateRequest(
                " Dr. New Doctor ", "Dr.New@MediQueue.test", " 9876509999 ", "Doctor123",
                30L, " Cardiology ", "MBBS, MD", "REG-100", 10, new BigDecimal("750.00"), 20, " Fictional bio ");
        DoctorResponse response = doctorService.createDoctor(request, ADMIN_EMAIL, IP);

        assertThat(response.id()).isEqualTo(51L);
        assertThat(response.email()).isEqualTo("dr.new@mediqueue.test");
        assertThat(response.fullName()).isEqualTo("Dr. New Doctor");
        assertThat(response.specialization()).isEqualTo("Cardiology");
        assertThat(response.departmentName()).isEqualTo("Cardiology");
        assertThat(response.branchName()).isEqualTo("Kothrud Branch");
        assertThat(response.hospitalName()).isEqualTo("Sunrise Hospital");
        assertThat(response.enabled()).isTrue();
        assertThat(response.scheduleCount()).isZero();
        assertThat(response.bio()).isEqualTo("Fictional bio");
        assertThat(doctorUser.getRole()).isEqualTo(Role.DOCTOR);
        verify(passwordEncoder).encode("Doctor123");
        verify(auditService).record(eq(admin), eq("DOCTOR_CREATED"), eq("DOCTOR"), eq("51"), anyMap(), eq(IP));
    }

    @Test
    void createDoctorRejectsDuplicateEmail() {
        when(departmentRepository.findById(30L)).thenReturn(Optional.of(department));
        when(userRepository.existsByEmailIgnoreCase("dr.mehta@mediqueue.test")).thenReturn(true);

        DoctorCreateRequest request = new DoctorCreateRequest(
                "Dr. Duplicate", "dr.mehta@mediqueue.test", null, "Doctor123",
                30L, "Cardiology", null, null, 5, new BigDecimal("500.00"), 15, null);

        assertThatThrownBy(() -> doctorService.createDoctor(request, ADMIN_EMAIL, IP))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("already exists");

        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void createDoctorRejectsUnknownDepartment() {
        when(departmentRepository.findById(99L)).thenReturn(Optional.empty());

        DoctorCreateRequest request = new DoctorCreateRequest(
                "Dr. Lost", "dr.lost@mediqueue.test", null, "Doctor123",
                99L, "Cardiology", null, null, 5, new BigDecimal("500.00"), 15, null);

        assertThatThrownBy(() -> doctorService.createDoctor(request, ADMIN_EMAIL, IP))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Department not found");
    }

    @Test
    void setDoctorEnabledAlsoTogglesLoginAccount() {
        when(doctorRepository.findById(50L)).thenReturn(Optional.of(doctor));
        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(admin));
        when(doctorRepository.save(any(Doctor.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DoctorResponse response = doctorService.setDoctorEnabled(50L, false, ADMIN_EMAIL, IP);

        assertThat(response.enabled()).isFalse();
        assertThat(response.accountEnabled()).isFalse();
        assertThat(doctorUser.isEnabled()).isFalse();
        verify(auditService).record(eq(admin), eq("DOCTOR_STATUS_CHANGED"), eq("DOCTOR"), eq("50"),
                anyMap(), eq(IP));
    }

    @Test
    void deleteDoctorRemovesSchedulesProfileAndAccount() {
        when(doctorRepository.findById(50L)).thenReturn(Optional.of(doctor));
        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(admin));

        doctorService.deleteDoctor(50L, ADMIN_EMAIL, IP);

        verify(scheduleRepository).deleteByDoctorId(50L);
        verify(doctorRepository).delete(doctor);
        verify(auditLogRepository).detachUser(40L);
        verify(userRepository).delete(doctorUser);
        verify(auditService).record(eq(admin), eq("DOCTOR_REMOVED"), eq("DOCTOR"), eq("50"), anyMap(), eq(IP));
    }

    @Test
    void createScheduleRejectsEndBeforeStart() {
        when(doctorRepository.findById(50L)).thenReturn(Optional.of(doctor));

        ScheduleRequest request = new ScheduleRequest(1, LocalTime.parse("10:00"), LocalTime.parse("09:00"),
                20, 12, null);
        assertThatThrownBy(() -> doctorService.createSchedule(50L, request, ADMIN_EMAIL, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("End time must be after start time");

        verify(scheduleRepository, never()).saveAndFlush(any());
    }

    @Test
    void createScheduleRejectsWindowNotDivisibleBySlotDuration() {
        when(doctorRepository.findById(50L)).thenReturn(Optional.of(doctor));

        ScheduleRequest request = new ScheduleRequest(1, LocalTime.parse("09:00"), LocalTime.parse("10:00"),
                25, 12, null);
        assertThatThrownBy(() -> doctorService.createSchedule(50L, request, ADMIN_EMAIL, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("exact multiple");
    }

    @Test
    void createScheduleRejectsOverlapWithExistingSchedule() {
        when(doctorRepository.findById(50L)).thenReturn(Optional.of(doctor));
        when(scheduleRepository.findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(50L, 1))
                .thenReturn(List.of(existingSchedule(60L, 1, "09:00", "13:00")));

        ScheduleRequest request = new ScheduleRequest(1, LocalTime.parse("12:00"), LocalTime.parse("15:00"),
                20, 10, null);
        assertThatThrownBy(() -> doctorService.createSchedule(50L, request, ADMIN_EMAIL, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("overlaps an existing schedule on Monday");

        verify(scheduleRepository, never()).saveAndFlush(any());
    }

    @Test
    void createScheduleCreatesScheduleAndAudits() {
        when(doctorRepository.findById(50L)).thenReturn(Optional.of(doctor));
        when(scheduleRepository.findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(50L, 1))
                .thenReturn(List.of(existingSchedule(60L, 1, "09:00", "13:00")));
        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(admin));
        when(scheduleRepository.saveAndFlush(any(DoctorSchedule.class))).thenAnswer(invocation -> {
            DoctorSchedule schedule = invocation.getArgument(0);
            schedule.setId(61L);
            return schedule;
        });

        ScheduleRequest request = new ScheduleRequest(1, LocalTime.parse("14:00"), LocalTime.parse("17:00"),
                20, 9, null);
        ScheduleResponse response = doctorService.createSchedule(50L, request, ADMIN_EMAIL, IP);

        assertThat(response.id()).isEqualTo(61L);
        assertThat(response.doctorId()).isEqualTo(50L);
        assertThat(response.dayOfWeek()).isEqualTo(1);
        assertThat(response.dayName()).isEqualTo("Monday");
        assertThat(response.startTime()).isEqualTo(LocalTime.parse("14:00"));
        assertThat(response.endTime()).isEqualTo(LocalTime.parse("17:00"));
        assertThat(response.slotsPerDay()).isEqualTo(9);
        assertThat(response.maxTokens()).isEqualTo(9);
        assertThat(response.enabled()).isTrue();
        verify(auditService).record(eq(admin), eq("SCHEDULE_CREATED"), eq("DOCTOR_SCHEDULE"), eq("61"),
                anyMap(), eq(IP));
    }

    @Test
    void updateScheduleIgnoresItselfWhenCheckingOverlap() {
        DoctorSchedule schedule = existingSchedule(60L, 1, "09:00", "13:00");
        DoctorSchedule other = existingSchedule(61L, 1, "14:00", "17:00");
        when(scheduleRepository.findById(60L)).thenReturn(Optional.of(schedule));
        when(scheduleRepository.findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(50L, 1))
                .thenReturn(List.of(schedule, other));
        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(admin));
        when(scheduleRepository.saveAndFlush(any(DoctorSchedule.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ScheduleRequest request = new ScheduleRequest(1, LocalTime.parse("09:00"), LocalTime.parse("13:00"),
                20, 15, null);
        ScheduleResponse response = doctorService.updateSchedule(60L, request, ADMIN_EMAIL, IP);

        assertThat(response.maxTokens()).isEqualTo(15);
        assertThat(response.slotsPerDay()).isEqualTo(12);
        verify(auditService).record(eq(admin), eq("SCHEDULE_UPDATED"), eq("DOCTOR_SCHEDULE"), eq("60"),
                anyMap(), eq(IP));
    }

    @Test
    void updateScheduleRejectsOverlapWithAnotherSchedule() {
        DoctorSchedule schedule = existingSchedule(60L, 1, "09:00", "13:00");
        DoctorSchedule other = existingSchedule(61L, 1, "14:00", "17:00");
        when(scheduleRepository.findById(60L)).thenReturn(Optional.of(schedule));
        when(scheduleRepository.findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(50L, 1))
                .thenReturn(List.of(schedule, other));

        ScheduleRequest request = new ScheduleRequest(1, LocalTime.parse("16:00"), LocalTime.parse("18:00"),
                20, 12, null);
        assertThatThrownBy(() -> doctorService.updateSchedule(60L, request, ADMIN_EMAIL, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("overlaps an existing schedule on Monday");

        verify(scheduleRepository, never()).saveAndFlush(any());
    }

    @Test
    void deleteScheduleRemovesScheduleAndAudits() {
        DoctorSchedule schedule = existingSchedule(60L, 2, "09:00", "13:00");
        when(scheduleRepository.findById(60L)).thenReturn(Optional.of(schedule));
        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(admin));

        doctorService.deleteSchedule(60L, ADMIN_EMAIL, IP);

        verify(scheduleRepository).delete(schedule);
        verify(auditService).record(eq(admin), eq("SCHEDULE_DELETED"), eq("DOCTOR_SCHEDULE"), eq("60"),
                anyMap(), eq(IP));
    }

    @Test
    void deleteDoctorRejectsDoctorWithAppointmentHistory() {
        when(doctorRepository.findById(50L)).thenReturn(Optional.of(doctor));
        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(admin));
        when(appointmentRepository.existsByDoctorId(50L)).thenReturn(true);

        assertThatThrownBy(() -> doctorService.deleteDoctor(50L, ADMIN_EMAIL, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("appointment records");

        verify(doctorRepository, never()).delete(any(Doctor.class));
        verify(userRepository, never()).delete(any(User.class));
        verify(auditService, never()).record(any(), eq("DOCTOR_REMOVED"), any(), any(), anyMap(), any());
    }

    @Test
    void deleteDoctorRejectsDoctorWithTokenHistory() {
        when(doctorRepository.findById(50L)).thenReturn(Optional.of(doctor));
        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(admin));
        when(queueTokenRepository.existsByDoctorId(50L)).thenReturn(true);

        assertThatThrownBy(() -> doctorService.deleteDoctor(50L, ADMIN_EMAIL, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("token records");

        verify(doctorRepository, never()).delete(any(Doctor.class));
        verify(userRepository, never()).delete(any(User.class));
        verify(auditService, never()).record(any(), eq("DOCTOR_REMOVED"), any(), any(), anyMap(), any());
    }

    @Test
    void deleteScheduleRejectsScheduleWithBookedAppointments() {
        DoctorSchedule schedule = existingSchedule(60L, 2, "09:00", "13:00");
        when(scheduleRepository.findById(60L)).thenReturn(Optional.of(schedule));
        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(admin));
        when(appointmentRepository.existsByScheduleIdAndStatus(60L, AppointmentStatus.BOOKED)).thenReturn(true);

        assertThatThrownBy(() -> doctorService.deleteSchedule(60L, ADMIN_EMAIL, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("booked appointments");

        verify(scheduleRepository, never()).delete(any());
        verify(appointmentRepository, never()).detachSchedule(60L);
    }
}
