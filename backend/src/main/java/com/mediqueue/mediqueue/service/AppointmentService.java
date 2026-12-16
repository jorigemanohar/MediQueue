package com.mediqueue.mediqueue.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mediqueue.mediqueue.dto.AppointmentBookRequest;
import com.mediqueue.mediqueue.dto.AppointmentResponse;
import com.mediqueue.mediqueue.dto.AppointmentStatusUpdateRequest;
import com.mediqueue.mediqueue.dto.CancelAppointmentRequest;
import com.mediqueue.mediqueue.dto.DoctorSlotsResponse;
import com.mediqueue.mediqueue.dto.PatientLookupResponse;
import com.mediqueue.mediqueue.dto.ReceptionAppointmentRequest;
import com.mediqueue.mediqueue.dto.RescheduleRequest;
import com.mediqueue.mediqueue.dto.ScheduleResponse;
import com.mediqueue.mediqueue.dto.ScheduleSlotsResponse;
import com.mediqueue.mediqueue.dto.SlotOptionResponse;
import com.mediqueue.mediqueue.entity.Appointment;
import com.mediqueue.mediqueue.entity.AppointmentStatus;
import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.DoctorSchedule;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.QueueToken;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.BadRequestException;
import com.mediqueue.mediqueue.exception.DuplicateResourceException;
import com.mediqueue.mediqueue.exception.ResourceNotFoundException;
import com.mediqueue.mediqueue.repository.AppointmentRepository;
import com.mediqueue.mediqueue.repository.AppointmentSpecifications;
import com.mediqueue.mediqueue.repository.DoctorRepository;
import com.mediqueue.mediqueue.repository.DoctorScheduleRepository;
import com.mediqueue.mediqueue.repository.PatientRepository;
import com.mediqueue.mediqueue.repository.PatientSpecifications;
import com.mediqueue.mediqueue.repository.UserRepository;

@Service
public class AppointmentService {

    public static final int BOOKING_HORIZON_DAYS = 60;

    private static final String INVALID_SLOT_MESSAGE = "The selected time is not an available slot for this schedule.";
    private static final String SLOT_TAKEN_MESSAGE = "This slot is no longer available. Please choose another slot.";
    private static final Pattern CAREGIVER_PHONE_PATTERN = Pattern.compile("^[0-9+() -]{7,20}$");

    private final AppointmentRepository appointmentRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final DoctorScheduleRepository scheduleRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final TokenService tokenService;
    private final NotificationService notificationService;
    private final Clock clock;

    public AppointmentService(AppointmentRepository appointmentRepository,
                              PatientRepository patientRepository,
                              DoctorRepository doctorRepository,
                              DoctorScheduleRepository scheduleRepository,
                              UserRepository userRepository,
                              AuditService auditService,
                              TokenService tokenService,
                              NotificationService notificationService,
                              Clock clock) {
        this.appointmentRepository = appointmentRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.scheduleRepository = scheduleRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.tokenService = tokenService;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    // ---- Slot availability ----

    @Transactional(readOnly = true)
    public DoctorSlotsResponse getDoctorSlots(Long doctorId, LocalDate date) {
        Doctor doctor = requireVisibleDoctor(doctorId);
        return buildSlots(doctor, date);
    }

    private DoctorSlotsResponse buildSlots(Doctor doctor, LocalDate date) {
        LocalDate today = LocalDate.now(clock);
        LocalTime now = LocalTime.now(clock);
        int dayOfWeek = date.getDayOfWeek().getValue();
        String dayName = ScheduleResponse.dayName(dayOfWeek);

        List<DoctorSchedule> daySchedules = scheduleRepository
                .findByDoctorIdAndEnabledTrueOrderByDayOfWeekAscStartTimeAsc(doctor.getId()).stream()
                .filter(schedule -> schedule.getDayOfWeek() == dayOfWeek)
                .toList();
        Set<LocalTime> bookedStarts = appointmentRepository
                .findByDoctorIdAndAppointmentDateAndStatusOrderByStartTimeAsc(
                        doctor.getId(), date, AppointmentStatus.BOOKED).stream()
                .map(Appointment::getStartTime)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        boolean pastDate = date.isBefore(today);
        boolean beyondHorizon = date.isAfter(today.plusDays(BOOKING_HORIZON_DAYS));
        boolean isToday = date.equals(today);

        List<ScheduleSlotsResponse> scheduleSlots = new ArrayList<>();
        int totalAvailable = 0;
        for (DoctorSchedule schedule : daySchedules) {
            int duration = schedule.getSlotDurationMinutes();
            int slotsPerDay = ScheduleResponse.slotsPerDay(schedule);
            int capacity = Math.min(slotsPerDay, schedule.getMaxTokens());
            List<SlotOptionResponse> options = new ArrayList<>();
            int bookedCount = 0;
            int availableCount = 0;
            for (int i = 0; i < capacity; i++) {
                LocalTime start = schedule.getStartTime().plusMinutes((long) i * duration);
                LocalTime end = start.plusMinutes(duration);
                String status;
                if (pastDate || (isToday && !start.isAfter(now))) {
                    status = "PAST";
                } else if (bookedStarts.contains(start)) {
                    status = "BOOKED";
                    bookedCount++;
                } else {
                    status = "AVAILABLE";
                    availableCount++;
                }
                options.add(new SlotOptionResponse(start, end, status));
            }
            totalAvailable += availableCount;
            scheduleSlots.add(new ScheduleSlotsResponse(
                    schedule.getId(),
                    schedule.getStartTime(),
                    schedule.getEndTime(),
                    duration,
                    schedule.getMaxTokens(),
                    slotsPerDay,
                    capacity,
                    bookedCount,
                    availableCount,
                    List.copyOf(options)));
        }

        boolean withinWindow = !pastDate && !beyondHorizon;
        boolean bookable = withinWindow && totalAvailable > 0;
        String message = null;
        if (pastDate) {
            message = "This date is in the past. Choose today or a later date.";
        } else if (beyondHorizon) {
            message = "Appointments can be booked at most " + BOOKING_HORIZON_DAYS + " days in advance.";
        } else if (daySchedules.isEmpty()) {
            message = doctor.getUser().getFullName() + " has no consultation hours on " + dayName + ".";
        } else if (totalAvailable == 0) {
            message = "No slots are available on " + dayName + ", " + date + ". Try another date.";
        }

        return new DoctorSlotsResponse(
                doctor.getId(),
                doctor.getUser().getFullName(),
                doctor.getSpecialization(),
                date,
                dayOfWeek,
                dayName,
                bookable,
                message,
                List.copyOf(scheduleSlots));
    }

    // ---- Booking ----

    @Transactional
    public AppointmentResponse bookForPatient(String email, AppointmentBookRequest request, String ipAddress) {
        Patient patient = requirePatient(email);
        requireEnabledAccount(patient);
        User actor = patient.getUser();
        CaregiverDetails caregiver = resolveCaregiver(request.bookedForSomeoneElse(), request.caregiverName(),
                request.caregiverRelationship(), request.caregiverPhone());
        ResolvedSlot slot = resolveSlot(request.doctorId(), request.scheduleId(),
                request.appointmentDate(), request.startTime());
        return createBooking(patient, slot, request.reason(), actor, "PATIENT", caregiver, ipAddress);
    }

    @Transactional
    public AppointmentResponse bookForPatientByReception(String receptionistEmail, ReceptionAppointmentRequest request,
                                                         String ipAddress) {
        User actor = requireActor(receptionistEmail);
        Patient patient = patientRepository.findById(request.patientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found."));
        requireEnabledAccount(patient);
        ResolvedSlot slot = resolveSlot(request.doctorId(), request.scheduleId(),
                request.appointmentDate(), request.startTime());
        return createBooking(patient, slot, request.reason(), actor, "RECEPTIONIST", CaregiverDetails.none(), ipAddress);
    }

    private AppointmentResponse createBooking(Patient patient, ResolvedSlot slot, String reason,
                                              User actor, String bookedBy, CaregiverDetails caregiver,
                                              String ipAddress) {
        ensureSlotOpen(slot.doctor().getId(), patient.getId(), slot.date(), slot.startTime(), slot.endTime(), null);

        Appointment appointment = new Appointment();
        appointment.setPatient(patient);
        appointment.setDoctor(slot.doctor());
        appointment.setSchedule(slot.schedule());
        appointment.setAppointmentDate(slot.date());
        appointment.setStartTime(slot.startTime());
        appointment.setEndTime(slot.endTime());
        appointment.setStatus(AppointmentStatus.BOOKED);
        appointment.setReason(trimToNull(reason));
        appointment.setAssistedBooking(caregiver.assisted());
        appointment.setCaregiverName(caregiver.name());
        appointment.setCaregiverRelationship(caregiver.relationship());
        appointment.setCaregiverPhone(caregiver.phone());
        appointment = saveBooking(appointment);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("patientId", patient.getId());
        details.put("doctorId", slot.doctor().getId());
        details.put("scheduleId", slot.schedule().getId());
        details.put("appointmentDate", slot.date().toString());
        details.put("startTime", slot.startTime().toString());
        details.put("bookedBy", bookedBy);
        details.put("assistedBooking", caregiver.assisted());
        if (caregiver.assisted()) {
            details.put("caregiverName", caregiver.name());
            if (caregiver.relationship() != null) {
                details.put("caregiverRelationship", caregiver.relationship());
            }
        }
        auditService.record(actor, "APPOINTMENT_BOOKED", "APPOINTMENT", String.valueOf(appointment.getId()),
                details, ipAddress);

        QueueToken token = tokenService.issueForAppointment(appointment, actor, ipAddress);
        notificationService.appointmentBooked(appointment, token);

        return AppointmentResponse.from(appointment);
    }

    private Appointment saveBooking(Appointment appointment) {
        try {
            return appointmentRepository.saveAndFlush(appointment);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException(SLOT_TAKEN_MESSAGE);
        }
    }

    // ---- Reschedule ----

    @Transactional
    public AppointmentResponse rescheduleForPatient(String email, Long appointmentId,
                                                    RescheduleRequest request, String ipAddress) {
        Patient patient = requirePatient(email);
        Appointment appointment = appointmentRepository.findByIdAndPatientId(appointmentId, patient.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));
        return doReschedule(appointment, request, patient.getUser(), "PATIENT", ipAddress);
    }

    @Transactional
    public AppointmentResponse rescheduleForReception(String receptionistEmail, Long appointmentId,
                                                      RescheduleRequest request, String ipAddress) {
        User actor = requireActor(receptionistEmail);
        Appointment appointment = requireAppointment(appointmentId);
        return doReschedule(appointment, request, actor, "RECEPTIONIST", ipAddress);
    }

    private AppointmentResponse doReschedule(Appointment appointment, RescheduleRequest request,
                                             User actor, String changedBy, String ipAddress) {
        if (appointment.getStatus() != AppointmentStatus.BOOKED) {
            throw new BadRequestException("Only booked appointments can be rescheduled.");
        }
        LocalDate today = LocalDate.now(clock);
        LocalTime now = LocalTime.now(clock);
        if (isPastSlot(appointment.getAppointmentDate(), appointment.getStartTime(), today, now)) {
            throw new BadRequestException("Past appointments cannot be rescheduled.");
        }

        DoctorSchedule newSchedule = scheduleRepository.findById(request.scheduleId())
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        Long newDoctorId = newSchedule.getDoctor().getId();
        ResolvedSlot slot = resolveSlot(newDoctorId, newSchedule.getId(),
                request.appointmentDate(), request.startTime());

        ensureSlotOpen(newDoctorId, appointment.getPatient().getId(),
                slot.date(), slot.startTime(), slot.endTime(), appointment.getId());

        LocalDate previousDate = appointment.getAppointmentDate();
        LocalTime previousStart = appointment.getStartTime();
        Doctor previousDoctor = appointment.getDoctor();
        Long previousDoctorId = previousDoctor.getId();

        appointment.setDoctor(slot.doctor());
        appointment.setSchedule(slot.schedule());
        appointment.setAppointmentDate(slot.date());
        appointment.setStartTime(slot.startTime());
        appointment.setEndTime(slot.endTime());
        appointment = saveBooking(appointment);

        auditService.record(actor, "APPOINTMENT_RESCHEDULED", "APPOINTMENT", String.valueOf(appointment.getId()),
                Map.of("patientId", appointment.getPatient().getId(),
                        "doctorId", slot.doctor().getId(),
                        "previousDoctorId", previousDoctorId,
                        "appointmentDate", slot.date().toString(),
                        "previousDate", previousDate.toString(),
                        "startTime", slot.startTime().toString(),
                        "previousStartTime", previousStart.toString(),
                        "changedBy", changedBy), ipAddress);

        tokenService.cancelActiveForAppointment(appointment, "Appointment rescheduled", actor, ipAddress);
        QueueToken newToken = tokenService.issueForAppointment(appointment, actor, ipAddress);
        notificationService.appointmentRescheduled(appointment, newToken, previousDoctor,
                previousDate, previousStart);

        return AppointmentResponse.from(appointment);
    }

    // ---- Cancel ----

    @Transactional
    public AppointmentResponse cancelForPatient(String email, Long appointmentId,
                                                CancelAppointmentRequest request, String ipAddress) {
        Patient patient = requirePatient(email);
        Appointment appointment = appointmentRepository.findByIdAndPatientId(appointmentId, patient.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));
        LocalDate today = LocalDate.now(clock);
        if (isPastSlot(appointment.getAppointmentDate(), appointment.getStartTime(), today, LocalTime.now(clock))) {
            throw new BadRequestException("Past appointments cannot be cancelled online. Please contact the hospital reception.");
        }
        return doCancel(appointment, request, patient.getUser(), "PATIENT", ipAddress);
    }

    @Transactional
    public AppointmentResponse cancelForReception(String receptionistEmail, Long appointmentId,
                                                  CancelAppointmentRequest request, String ipAddress) {
        User actor = requireActor(receptionistEmail);
        Appointment appointment = requireAppointment(appointmentId);
        return doCancel(appointment, request, actor, "RECEPTIONIST", ipAddress);
    }

    private AppointmentResponse doCancel(Appointment appointment, CancelAppointmentRequest request,
                                         User actor, String cancelledBy, String ipAddress) {
        if (appointment.getStatus() != AppointmentStatus.BOOKED) {
            throw new BadRequestException("Only booked appointments can be cancelled.");
        }
        appointment.setStatus(AppointmentStatus.CANCELLED);
        appointment.setCancellationReason(request == null ? null : trimToNull(request.reason()));
        appointment.setCancelledAt(Instant.now());
        appointment = appointmentRepository.saveAndFlush(appointment);

        Map<String, Object> details = new HashMap<>();
        details.put("patientId", appointment.getPatient().getId());
        details.put("doctorId", appointment.getDoctor().getId());
        details.put("appointmentDate", appointment.getAppointmentDate().toString());
        details.put("startTime", appointment.getStartTime().toString());
        details.put("cancelledBy", cancelledBy);
        if (appointment.getCancellationReason() != null) {
            details.put("reason", appointment.getCancellationReason());
        }
        auditService.record(actor, "APPOINTMENT_CANCELLED", "APPOINTMENT", String.valueOf(appointment.getId()),
                details, ipAddress);

        tokenService.cancelActiveForAppointment(appointment, "Appointment cancelled", actor, ipAddress);
        notificationService.appointmentCancelled(appointment, actor, cancelledBy);

        return AppointmentResponse.from(appointment);
    }

    // ---- Status updates (COMPLETED / NO_SHOW) ----

    @Transactional
    public AppointmentResponse updateStatusByDoctor(String email, Long appointmentId,
                                                    AppointmentStatusUpdateRequest request, String ipAddress) {
        User user = requireActor(email);
        Doctor doctor = doctorRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found."));
        Appointment appointment = appointmentRepository.findByIdAndDoctorId(appointmentId, doctor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));
        return doUpdateStatus(appointment, request, user, "DOCTOR", ipAddress);
    }

    @Transactional
    public AppointmentResponse updateStatusByReception(String receptionistEmail, Long appointmentId,
                                                       AppointmentStatusUpdateRequest request, String ipAddress) {
        User actor = requireActor(receptionistEmail);
        Appointment appointment = requireAppointment(appointmentId);
        return doUpdateStatus(appointment, request, actor, "RECEPTIONIST", ipAddress);
    }

    private AppointmentResponse doUpdateStatus(Appointment appointment, AppointmentStatusUpdateRequest request,
                                               User actor, String markedBy, String ipAddress) {
        AppointmentStatus newStatus = request.status();
        if (newStatus != AppointmentStatus.COMPLETED && newStatus != AppointmentStatus.NO_SHOW) {
            throw new BadRequestException("Status can only be set to COMPLETED or NO_SHOW.");
        }
        if (appointment.getStatus() != AppointmentStatus.BOOKED) {
            throw new BadRequestException("Only booked appointments can be marked as completed or no-show.");
        }
        if (appointment.getAppointmentDate().isAfter(LocalDate.now(clock))) {
            throw new BadRequestException("Future appointments cannot be marked as completed or no-show.");
        }

        appointment.setStatus(newStatus);
        appointment = appointmentRepository.saveAndFlush(appointment);

        String action = newStatus == AppointmentStatus.COMPLETED ? "APPOINTMENT_COMPLETED" : "APPOINTMENT_NO_SHOW";
        auditService.record(actor, action, "APPOINTMENT", String.valueOf(appointment.getId()),
                Map.of("patientId", appointment.getPatient().getId(),
                        "doctorId", appointment.getDoctor().getId(),
                        "appointmentDate", appointment.getAppointmentDate().toString(),
                        "startTime", appointment.getStartTime().toString(),
                        "markedBy", markedBy), ipAddress);

        tokenService.syncWithAppointmentStatus(appointment, newStatus, actor, ipAddress);
        notificationService.appointmentStatusChanged(appointment, newStatus);

        return AppointmentResponse.from(appointment);
    }

    // ---- Listings ----

    @Transactional(readOnly = true)
    public Page<AppointmentResponse> listForPatient(String email, String scope, int page, int size) {
        Patient patient = requirePatient(email);
        String normalizedScope = normalizeScope(scope);
        Pageable pageable = pageableFor(normalizedScope, page, size);
        return appointmentRepository
                .findAll(AppointmentSpecifications.forPatient(patient.getId(), normalizedScope, LocalDate.now(clock)), pageable)
                .map(AppointmentResponse::from);
    }

    @Transactional(readOnly = true)
    public Page<AppointmentResponse> listForDoctor(String email, LocalDate date, AppointmentStatus status,
                                                   String scope, int page, int size) {
        User user = requireActor(email);
        Doctor doctor = doctorRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found."));
        String normalizedScope = normalizeScope(scope);
        Pageable pageable = pageableFor(normalizedScope, page, size);
        return appointmentRepository
                .findAll(AppointmentSpecifications.forDoctor(doctor.getId(), date, status, normalizedScope, LocalDate.now(clock)), pageable)
                .map(AppointmentResponse::from);
    }

    @Transactional(readOnly = true)
    public Page<AppointmentResponse> listForReception(Long patientId, Long doctorId, LocalDate date,
                                                      AppointmentStatus status, String query,
                                                      String scope, int page, int size) {
        String normalizedScope = normalizeScope(scope);
        Pageable pageable = pageableFor(normalizedScope, page, size);
        return appointmentRepository
                .findAll(AppointmentSpecifications.forReception(patientId, doctorId, date, status, query,
                        normalizedScope, LocalDate.now(clock)), pageable)
                .map(AppointmentResponse::from);
    }

    @Transactional(readOnly = true)
    public Page<PatientLookupResponse> lookupPatients(String query, int page, int size) {
        Pageable pageable = PageRequest.of(clampPage(page), clampSize(size),
                Sort.by(Sort.Order.asc("user.fullName")));
        return patientRepository.findAll(PatientSpecifications.searchable(query), pageable)
                .map(PatientLookupResponse::from);
    }

    // ---- Helpers ----

    private ResolvedSlot resolveSlot(Long doctorId, Long scheduleId, LocalDate date, LocalTime startTime) {
        Doctor doctor = requireVisibleDoctor(doctorId);
        DoctorSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        if (!schedule.getDoctor().getId().equals(doctor.getId())) {
            throw new BadRequestException("The selected schedule does not belong to this doctor.");
        }
        if (!schedule.isEnabled()) {
            throw new BadRequestException("This consultation schedule is not active.");
        }

        LocalDate today = LocalDate.now(clock);
        LocalTime now = LocalTime.now(clock);
        if (date.isBefore(today)) {
            throw new BadRequestException("Appointments cannot be booked for a past date.");
        }
        if (date.isAfter(today.plusDays(BOOKING_HORIZON_DAYS))) {
            throw new BadRequestException("Appointments can be booked at most " + BOOKING_HORIZON_DAYS + " days in advance.");
        }
        int weekday = date.getDayOfWeek().getValue();
        if (schedule.getDayOfWeek() != weekday) {
            throw new BadRequestException("The selected date is a " + ScheduleResponse.dayName(weekday)
                    + ", but this schedule runs on " + ScheduleResponse.dayName(schedule.getDayOfWeek()) + ".");
        }
        if (startTime.getSecond() != 0 || startTime.getNano() != 0) {
            throw new BadRequestException(INVALID_SLOT_MESSAGE);
        }
        int duration = schedule.getSlotDurationMinutes();
        long offset = Duration.between(schedule.getStartTime(), startTime).toMinutes();
        int capacity = Math.min(ScheduleResponse.slotsPerDay(schedule), schedule.getMaxTokens());
        if (offset < 0 || offset % duration != 0 || offset / duration >= capacity) {
            throw new BadRequestException(INVALID_SLOT_MESSAGE);
        }
        LocalTime endTime = startTime.plusMinutes(duration);
        if (isPastSlot(date, startTime, today, now)) {
            throw new BadRequestException("This slot has already passed. Please choose a later slot.");
        }
        return new ResolvedSlot(doctor, schedule, date, startTime, endTime);
    }

    private void ensureSlotOpen(Long doctorId, Long patientId, LocalDate date,
                                LocalTime startTime, LocalTime endTime, Long excludeId) {
        boolean doctorSlotTaken = excludeId == null
                ? appointmentRepository.existsByDoctorIdAndAppointmentDateAndStartTimeAndStatus(
                        doctorId, date, startTime, AppointmentStatus.BOOKED)
                : appointmentRepository.existsByDoctorIdAndAppointmentDateAndStartTimeAndStatusAndIdNot(
                        doctorId, date, startTime, AppointmentStatus.BOOKED, excludeId);
        if (doctorSlotTaken) {
            throw new DuplicateResourceException(SLOT_TAKEN_MESSAGE);
        }

        boolean doctorOverlap = excludeId == null
                ? appointmentRepository.existsByDoctorIdAndAppointmentDateAndStatusAndStartTimeLessThanAndEndTimeGreaterThan(
                        doctorId, date, AppointmentStatus.BOOKED, endTime, startTime)
                : appointmentRepository.existsByDoctorIdAndAppointmentDateAndStatusAndStartTimeLessThanAndEndTimeGreaterThanAndIdNot(
                        doctorId, date, AppointmentStatus.BOOKED, endTime, startTime, excludeId);
        if (doctorOverlap) {
            throw new BadRequestException("This time overlaps with another appointment for this doctor.");
        }

        boolean patientOverlap = excludeId == null
                ? appointmentRepository.existsByPatientIdAndAppointmentDateAndStatusAndStartTimeLessThanAndEndTimeGreaterThan(
                        patientId, date, AppointmentStatus.BOOKED, endTime, startTime)
                : appointmentRepository.existsByPatientIdAndAppointmentDateAndStatusAndStartTimeLessThanAndEndTimeGreaterThanAndIdNot(
                        patientId, date, AppointmentStatus.BOOKED, endTime, startTime, excludeId);
        if (patientOverlap) {
            throw new DuplicateResourceException("The patient already has another appointment during this time.");
        }
    }

    private boolean isPastSlot(LocalDate date, LocalTime startTime, LocalDate today, LocalTime now) {
        return date.isBefore(today) || (date.equals(today) && !startTime.isAfter(now));
    }

    private boolean isVisible(Department department) {
        return department.isEnabled() && department.getBranch().isEnabled()
                && department.getBranch().getHospital().isEnabled();
    }

    private Doctor requireVisibleDoctor(Long doctorId) {
        return doctorRepository.findById(doctorId)
                .filter(Doctor::isEnabled)
                .filter(doctor -> isVisible(doctor.getDepartment()))
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found."));
    }

    private Appointment requireAppointment(Long id) {
        return appointmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));
    }

    private User requireActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
    }

    private Patient requirePatient(String email) {
        User user = requireActor(email);
        return patientRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found."));
    }

    private void requireEnabledAccount(Patient patient) {
        if (!patient.getUser().isEnabled()) {
            throw new BadRequestException("This patient account is disabled and cannot book appointments.");
        }
    }

    private String normalizeScope(String scope) {
        if (scope == null || scope.isBlank()) {
            return "all";
        }
        String normalized = scope.trim().toLowerCase(Locale.ROOT);
        if (!normalized.equals("all") && !normalized.equals("upcoming") && !normalized.equals("past")) {
            throw new BadRequestException("Unknown scope. Use upcoming, past or all.");
        }
        return normalized;
    }

    private Pageable pageableFor(String scope, int page, int size) {
        Sort sort = "upcoming".equals(scope)
                ? Sort.by(Sort.Order.asc("appointmentDate"), Sort.Order.asc("startTime"))
                : Sort.by(Sort.Order.desc("appointmentDate"), Sort.Order.desc("startTime"));
        return PageRequest.of(clampPage(page), clampSize(size), sort);
    }

    private int clampPage(int page) {
        return Math.max(page, 0);
    }

    private int clampSize(int size) {
        return Math.min(Math.max(size, 1), 100);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private CaregiverDetails resolveCaregiver(Boolean bookedForSomeoneElse, String caregiverName,
                                              String caregiverRelationship, String caregiverPhone) {
        String name = trimToNull(caregiverName);
        String relationship = trimToNull(caregiverRelationship);
        String phone = trimToNull(caregiverPhone);
        boolean requested = Boolean.TRUE.equals(bookedForSomeoneElse)
                || name != null || relationship != null || phone != null;
        if (!requested) {
            return CaregiverDetails.none();
        }
        if (name == null) {
            throw new BadRequestException("Caregiver name is required for caregiver-assisted booking.");
        }
        if (name.length() > 120) {
            throw new BadRequestException("Caregiver name must be at most 120 characters.");
        }
        if (relationship != null && relationship.length() > 60) {
            throw new BadRequestException("Caregiver relationship must be at most 60 characters.");
        }
        if (phone != null && !CAREGIVER_PHONE_PATTERN.matcher(phone).matches()) {
            throw new BadRequestException(
                    "Caregiver phone must be 7-20 characters using digits, spaces, +, -, or parentheses.");
        }
        return new CaregiverDetails(true, name, relationship, phone);
    }

    private record ResolvedSlot(Doctor doctor, DoctorSchedule schedule, LocalDate date,
                                LocalTime startTime, LocalTime endTime) {
    }

    private record CaregiverDetails(boolean assisted, String name, String relationship, String phone) {
        static CaregiverDetails none() {
            return new CaregiverDetails(false, null, null, null);
        }
    }
}
