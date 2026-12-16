package com.mediqueue.mediqueue.service;

import java.time.Duration;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mediqueue.mediqueue.dto.DoctorCreateRequest;
import com.mediqueue.mediqueue.dto.DoctorResponse;
import com.mediqueue.mediqueue.dto.DoctorUpdateRequest;
import com.mediqueue.mediqueue.dto.ScheduleRequest;
import com.mediqueue.mediqueue.dto.ScheduleResponse;
import com.mediqueue.mediqueue.entity.AppointmentStatus;
import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.DoctorSchedule;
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
import com.mediqueue.mediqueue.repository.DoctorSpecifications;
import com.mediqueue.mediqueue.repository.QueueTokenRepository;
import com.mediqueue.mediqueue.repository.UserRepository;

@Service
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final DoctorScheduleRepository scheduleRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final AppointmentRepository appointmentRepository;
    private final QueueTokenRepository queueTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public DoctorService(DoctorRepository doctorRepository,
                         DoctorScheduleRepository scheduleRepository,
                         DepartmentRepository departmentRepository,
                         UserRepository userRepository,
                         AuditLogRepository auditLogRepository,
                         AppointmentRepository appointmentRepository,
                         QueueTokenRepository queueTokenRepository,
                         PasswordEncoder passwordEncoder,
                         AuditService auditService) {
        this.doctorRepository = doctorRepository;
        this.scheduleRepository = scheduleRepository;
        this.departmentRepository = departmentRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.appointmentRepository = appointmentRepository;
        this.queueTokenRepository = queueTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Page<DoctorResponse> listDoctors(Long departmentId, String query, Pageable pageable) {
        String trimmedQuery = query == null || query.isBlank() ? null : query.trim();
        return doctorRepository.findAll(DoctorSpecifications.matches(departmentId, trimmedQuery), pageable)
                .map(doctor -> DoctorResponse.from(doctor, scheduleRepository.countByDoctorId(doctor.getId())));
    }

    @Transactional(readOnly = true)
    public DoctorResponse getDoctor(Long id) {
        Doctor doctor = requireDoctor(id);
        return DoctorResponse.from(doctor, scheduleRepository.countByDoctorId(doctor.getId()));
    }

    @Transactional
    public DoctorResponse createDoctor(DoctorCreateRequest request, String actorEmail, String ipAddress) {
        Department department = departmentRepository.findById(request.departmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department not found."));

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("An account with this email already exists.");
        }
        User actor = requireActor(actorEmail);

        User user = new User();
        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setPhone(trimToNull(request.phone()));
        user.setRole(Role.DOCTOR);
        user.setEnabled(true);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        try {
            user = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("An account with this email already exists.");
        }

        Doctor doctor = new Doctor();
        doctor.setUser(user);
        doctor.setDepartment(department);
        doctor.setSpecialization(request.specialization().trim());
        doctor.setQualification(trimToNull(request.qualification()));
        doctor.setRegistrationNumber(trimToNull(request.registrationNumber()));
        doctor.setExperienceYears(request.experienceYears());
        doctor.setConsultationFee(request.consultationFee());
        doctor.setConsultationDurationMinutes(request.consultationDurationMinutes());
        doctor.setBio(trimToNull(request.bio()));
        doctor.setEnabled(true);
        doctor = doctorRepository.saveAndFlush(doctor);

        auditService.record(actor, "DOCTOR_CREATED", "DOCTOR", String.valueOf(doctor.getId()),
                Map.of("email", email, "departmentId", department.getId(),
                        "specialization", doctor.getSpecialization()), ipAddress);

        return DoctorResponse.from(doctor, 0);
    }

    @Transactional
    public DoctorResponse updateDoctor(Long id, DoctorUpdateRequest request, String actorEmail, String ipAddress) {
        Doctor doctor = requireDoctor(id);
        Department department = departmentRepository.findById(request.departmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department not found."));
        User actor = requireActor(actorEmail);

        User user = doctor.getUser();
        user.setFullName(request.fullName().trim());
        user.setPhone(trimToNull(request.phone()));
        userRepository.save(user);

        doctor.setDepartment(department);
        doctor.setSpecialization(request.specialization().trim());
        doctor.setQualification(trimToNull(request.qualification()));
        doctor.setRegistrationNumber(trimToNull(request.registrationNumber()));
        doctor.setExperienceYears(request.experienceYears());
        doctor.setConsultationFee(request.consultationFee());
        doctor.setConsultationDurationMinutes(request.consultationDurationMinutes());
        doctor.setBio(trimToNull(request.bio()));
        doctor = doctorRepository.saveAndFlush(doctor);

        auditService.record(actor, "DOCTOR_UPDATED", "DOCTOR", String.valueOf(doctor.getId()),
                Map.of("email", user.getEmail(), "departmentId", department.getId(),
                        "specialization", doctor.getSpecialization()), ipAddress);

        return DoctorResponse.from(doctor, scheduleRepository.countByDoctorId(doctor.getId()));
    }

    @Transactional
    public DoctorResponse setDoctorEnabled(Long id, boolean enabled, String actorEmail, String ipAddress) {
        Doctor doctor = requireDoctor(id);
        User actor = requireActor(actorEmail);

        doctor.setEnabled(enabled);
        doctor = doctorRepository.save(doctor);

        User user = doctor.getUser();
        user.setEnabled(enabled);
        userRepository.save(user);

        auditService.record(actor, "DOCTOR_STATUS_CHANGED", "DOCTOR", String.valueOf(doctor.getId()),
                Map.of("enabled", enabled, "email", user.getEmail()), ipAddress);

        return DoctorResponse.from(doctor, scheduleRepository.countByDoctorId(doctor.getId()));
    }

    @Transactional
    public void deleteDoctor(Long id, String actorEmail, String ipAddress) {
        Doctor doctor = requireDoctor(id);
        User actor = requireActor(actorEmail);
        if (appointmentRepository.existsByDoctorId(doctor.getId())) {
            throw new BadRequestException(
                    "This doctor has appointment records and cannot be deleted. Disable the doctor instead.");
        }
        if (queueTokenRepository.existsByDoctorId(doctor.getId())) {
            throw new BadRequestException(
                    "This doctor has token records and cannot be deleted. Disable the doctor instead.");
        }
        User user = doctor.getUser();
        String email = user.getEmail();
        String fullName = user.getFullName();

        scheduleRepository.deleteByDoctorId(doctor.getId());
        doctorRepository.delete(doctor);
        doctorRepository.flush();
        auditLogRepository.detachUser(user.getId());
        userRepository.delete(user);

        auditService.record(actor, "DOCTOR_REMOVED", "DOCTOR", String.valueOf(id),
                Map.of("email", email, "fullName", fullName), ipAddress);
    }

    @Transactional(readOnly = true)
    public List<ScheduleResponse> listSchedules(Long doctorId) {
        requireDoctor(doctorId);
        return scheduleRepository.findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(doctorId).stream()
                .map(ScheduleResponse::from)
                .toList();
    }

    @Transactional
    public ScheduleResponse createSchedule(Long doctorId, ScheduleRequest request,
                                           String actorEmail, String ipAddress) {
        Doctor doctor = requireDoctor(doctorId);
        validateScheduleWindow(request);
        checkOverlap(doctorId, request.dayOfWeek(), request.startTime(), request.endTime(), null);
        User actor = requireActor(actorEmail);

        DoctorSchedule schedule = new DoctorSchedule();
        schedule.setDoctor(doctor);
        schedule.setDayOfWeek(request.dayOfWeek());
        schedule.setStartTime(request.startTime());
        schedule.setEndTime(request.endTime());
        schedule.setSlotDurationMinutes(request.slotDurationMinutes());
        schedule.setMaxTokens(request.maxTokens());
        schedule.setEnabled(request.enabled() == null || request.enabled());
        try {
            schedule = scheduleRepository.saveAndFlush(schedule);
        } catch (DataIntegrityViolationException ex) {
            throw new BadRequestException("This schedule conflicts with an existing schedule for the doctor.");
        }

        auditService.record(actor, "SCHEDULE_CREATED", "DOCTOR_SCHEDULE", String.valueOf(schedule.getId()),
                Map.of("doctorId", doctorId, "dayOfWeek", schedule.getDayOfWeek(),
                        "startTime", schedule.getStartTime().toString(),
                        "endTime", schedule.getEndTime().toString()), ipAddress);

        return ScheduleResponse.from(schedule);
    }

    @Transactional
    public ScheduleResponse updateSchedule(Long scheduleId, ScheduleRequest request,
                                           String actorEmail, String ipAddress) {
        DoctorSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        Long doctorId = schedule.getDoctor().getId();
        validateScheduleWindow(request);
        checkOverlap(doctorId, request.dayOfWeek(), request.startTime(), request.endTime(), scheduleId);
        User actor = requireActor(actorEmail);

        schedule.setDayOfWeek(request.dayOfWeek());
        schedule.setStartTime(request.startTime());
        schedule.setEndTime(request.endTime());
        schedule.setSlotDurationMinutes(request.slotDurationMinutes());
        schedule.setMaxTokens(request.maxTokens());
        if (request.enabled() != null) {
            schedule.setEnabled(request.enabled());
        }
        try {
            schedule = scheduleRepository.saveAndFlush(schedule);
        } catch (DataIntegrityViolationException ex) {
            throw new BadRequestException("This schedule conflicts with an existing schedule for the doctor.");
        }

        auditService.record(actor, "SCHEDULE_UPDATED", "DOCTOR_SCHEDULE", String.valueOf(schedule.getId()),
                Map.of("doctorId", doctorId, "dayOfWeek", schedule.getDayOfWeek(),
                        "startTime", schedule.getStartTime().toString(),
                        "endTime", schedule.getEndTime().toString()), ipAddress);

        return ScheduleResponse.from(schedule);
    }

    @Transactional
    public void deleteSchedule(Long scheduleId, String actorEmail, String ipAddress) {
        DoctorSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        User actor = requireActor(actorEmail);
        if (appointmentRepository.existsByScheduleIdAndStatus(scheduleId, AppointmentStatus.BOOKED)) {
            throw new BadRequestException(
                    "This schedule has booked appointments and cannot be deleted. Cancel or reschedule them first.");
        }
        Long doctorId = schedule.getDoctor().getId();
        int dayOfWeek = schedule.getDayOfWeek();
        String startTime = schedule.getStartTime().toString();
        String endTime = schedule.getEndTime().toString();

        appointmentRepository.detachSchedule(scheduleId);
        scheduleRepository.delete(schedule);
        scheduleRepository.flush();

        auditService.record(actor, "SCHEDULE_DELETED", "DOCTOR_SCHEDULE", String.valueOf(scheduleId),
                Map.of("doctorId", doctorId, "dayOfWeek", dayOfWeek,
                        "startTime", startTime, "endTime", endTime), ipAddress);
    }

    private void validateScheduleWindow(ScheduleRequest request) {
        LocalTime start = request.startTime();
        LocalTime end = request.endTime();
        if (!end.isAfter(start)) {
            throw new BadRequestException("End time must be after start time.");
        }
        long totalMinutes = Duration.between(start, end).toMinutes();
        if (totalMinutes < request.slotDurationMinutes()) {
            throw new BadRequestException("The schedule window is shorter than one slot.");
        }
        if (totalMinutes % request.slotDurationMinutes() != 0) {
            throw new BadRequestException("The schedule window must be an exact multiple of the slot duration.");
        }
        long slots = totalMinutes / request.slotDurationMinutes();
        if (slots > 200) {
            throw new BadRequestException("A schedule cannot contain more than 200 slots.");
        }
    }

    private void checkOverlap(Long doctorId, int dayOfWeek, LocalTime start, LocalTime end, Long excludeScheduleId) {
        List<DoctorSchedule> existing = scheduleRepository
                .findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(doctorId, dayOfWeek);
        for (DoctorSchedule other : existing) {
            if (excludeScheduleId != null && other.getId().equals(excludeScheduleId)) {
                continue;
            }
            boolean overlaps = start.isBefore(other.getEndTime()) && end.isAfter(other.getStartTime());
            if (overlaps) {
                throw new BadRequestException("This schedule overlaps an existing schedule on "
                        + ScheduleResponse.dayName(dayOfWeek) + " ("
                        + other.getStartTime() + " - " + other.getEndTime() + ").");
            }
        }
    }

    private Doctor requireDoctor(Long id) {
        return doctorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found."));
    }

    private User requireActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
