package com.mediqueue.mediqueue.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mediqueue.mediqueue.dto.AnalyticsBranchReport;
import com.mediqueue.mediqueue.dto.AnalyticsDailyPoint;
import com.mediqueue.mediqueue.dto.AnalyticsDepartmentCount;
import com.mediqueue.mediqueue.dto.AnalyticsDoctorWorkload;
import com.mediqueue.mediqueue.dto.AnalyticsHourlyCount;
import com.mediqueue.mediqueue.dto.AnalyticsOverviewResponse;
import com.mediqueue.mediqueue.dto.AnalyticsServiceQueueVolume;
import com.mediqueue.mediqueue.entity.AppointmentStatus;
import com.mediqueue.mediqueue.entity.Branch;
import com.mediqueue.mediqueue.entity.ServiceQueue;
import com.mediqueue.mediqueue.entity.ServiceTokenStatus;
import com.mediqueue.mediqueue.entity.TokenStatus;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.BadRequestException;
import com.mediqueue.mediqueue.exception.ResourceNotFoundException;
import com.mediqueue.mediqueue.repository.AppointmentRepository;
import com.mediqueue.mediqueue.repository.BranchRepository;
import com.mediqueue.mediqueue.repository.CheckInRepository;
import com.mediqueue.mediqueue.repository.DoctorRepository;
import com.mediqueue.mediqueue.repository.PatientRepository;
import com.mediqueue.mediqueue.repository.QueueTokenRepository;
import com.mediqueue.mediqueue.repository.ServiceQueueRepository;
import com.mediqueue.mediqueue.repository.ServiceTokenRepository;
import com.mediqueue.mediqueue.repository.UserRepository;

/**
 * Rule-based operational analytics computed directly from PostgreSQL rows with
 * JPQL aggregates and simple Java arithmetic. No AI/ML, no external service.
 */
@Service
public class AnalyticsService {

    public static final int DEFAULT_RANGE_DAYS = 7;
    public static final int MAX_RANGE_DAYS = 366;

    private static final Set<TokenStatus> ACTIVE_DOCTOR_STATUSES =
            EnumSet.of(TokenStatus.WAITING, TokenStatus.CHECKED_IN, TokenStatus.IN_CONSULTATION);
    private static final Set<ServiceTokenStatus> ACTIVE_SERVICE_STATUSES =
            EnumSet.of(ServiceTokenStatus.WAITING, ServiceTokenStatus.CALLED, ServiceTokenStatus.IN_SERVICE);

    private final AppointmentRepository appointmentRepository;
    private final QueueTokenRepository queueTokenRepository;
    private final ServiceTokenRepository serviceTokenRepository;
    private final CheckInRepository checkInRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final BranchRepository branchRepository;
    private final ServiceQueueRepository serviceQueueRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final Clock clock;

    public AnalyticsService(AppointmentRepository appointmentRepository,
                            QueueTokenRepository queueTokenRepository,
                            ServiceTokenRepository serviceTokenRepository,
                            CheckInRepository checkInRepository,
                            PatientRepository patientRepository,
                            DoctorRepository doctorRepository,
                            BranchRepository branchRepository,
                            ServiceQueueRepository serviceQueueRepository,
                            UserRepository userRepository,
                            AuditService auditService,
                            Clock clock) {
        this.appointmentRepository = appointmentRepository;
        this.queueTokenRepository = queueTokenRepository;
        this.serviceTokenRepository = serviceTokenRepository;
        this.checkInRepository = checkInRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.branchRepository = branchRepository;
        this.serviceQueueRepository = serviceQueueRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public AnalyticsOverviewResponse getOverview(String actorEmail, LocalDate from, LocalDate to, String ipAddress) {
        ZoneId zone = clock.getZone();
        LocalDate today = LocalDate.now(clock);
        LocalDate rangeTo = to != null ? to : today;
        LocalDate rangeFrom = from != null ? from : rangeTo.minusDays(DEFAULT_RANGE_DAYS - 1L);
        if (rangeFrom.isAfter(rangeTo)) {
            throw new BadRequestException("The start date must be on or before the end date.");
        }
        if (ChronoUnit.DAYS.between(rangeFrom, rangeTo) + 1 > MAX_RANGE_DAYS) {
            throw new BadRequestException("The report range can span at most " + MAX_RANGE_DAYS + " days.");
        }

        // ---- Appointments in range ----
        Map<LocalDate, long[]> perDay = new LinkedHashMap<>();
        for (LocalDate day = rangeFrom; !day.isAfter(rangeTo); day = day.plusDays(1)) {
            perDay.put(day, new long[5]); // total, completed, cancelled, noShow, booked
        }
        long rangeTotal = 0;
        long completed = 0;
        long cancelled = 0;
        long noShow = 0;
        for (Object[] row : appointmentRepository.countByDateAndStatusBetween(rangeFrom, rangeTo)) {
            LocalDate date = (LocalDate) row[0];
            AppointmentStatus status = (AppointmentStatus) row[1];
            long count = ((Number) row[2]).longValue();
            long[] bucket = perDay.get(date);
            if (bucket == null) {
                continue;
            }
            bucket[0] += count;
            rangeTotal += count;
            switch (status) {
                case COMPLETED -> {
                    bucket[1] += count;
                    completed += count;
                }
                case CANCELLED -> {
                    bucket[2] += count;
                    cancelled += count;
                }
                case NO_SHOW -> {
                    bucket[3] += count;
                    noShow += count;
                }
                case BOOKED -> bucket[4] += count;
            }
        }
        List<AnalyticsDailyPoint> dailySeries = perDay.entrySet().stream()
                .map(entry -> new AnalyticsDailyPoint(entry.getKey(), entry.getValue()[0], entry.getValue()[1],
                        entry.getValue()[2], entry.getValue()[3], entry.getValue()[4]))
                .toList();
        long pendingAppointments = appointmentRepository.countByStatusAndAppointmentDateGreaterThanEqual(
                AppointmentStatus.BOOKED, today);
        double noShowRate = percentage(noShow, completed + noShow);

        // ---- Patients ----
        long totalPatients = patientRepository.count();
        Instant rangeStart = rangeFrom.atStartOfDay(zone).toInstant();
        Instant rangeEndExclusive = rangeTo.plusDays(1).atStartOfDay(zone).toInstant();
        long newPatients = patientRepository
                .countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(rangeStart, rangeEndExclusive);

        // ---- Doctor queue tokens ----
        Map<Long, long[]> doctorTokensInRange = new HashMap<>();
        Map<Long, long[]> doctorWait = new HashMap<>();
        Map<Long, long[]> doctorConsult = new HashMap<>();
        Map<Long, long[]> branchWait = new HashMap<>();
        long[] overallWait = new long[2];
        long[] overallConsult = new long[2];
        for (Object[] row : queueTokenRepository.findMetricsBetween(rangeFrom, rangeTo)) {
            Long doctorId = ((Number) row[0]).longValue();
            Long branchId = ((Number) row[1]).longValue();
            Instant checkedInAt = (Instant) row[4];
            Instant consultationStartedAt = (Instant) row[6];
            Instant consultationCompletedAt = (Instant) row[7];
            doctorTokensInRange.computeIfAbsent(doctorId, key -> new long[1])[0]++;
            addDuration(doctorWait, doctorId, checkedInAt, consultationStartedAt);
            addSeconds(overallWait, checkedInAt, consultationStartedAt);
            addDuration(doctorConsult, doctorId, consultationStartedAt, consultationCompletedAt);
            addSeconds(overallConsult, consultationStartedAt, consultationCompletedAt);
            addDuration(branchWait, branchId, checkedInAt, consultationStartedAt);
        }

        // ---- Today's live queue snapshot ----
        Map<Long, long[]> doctorTodayCounts = new HashMap<>(); // [total, active]
        long doctorQueueActiveToday = 0;
        for (Object[] row : queueTokenRepository.countByDoctorAndStatusOnDate(today)) {
            Long doctorId = ((Number) row[0]).longValue();
            TokenStatus status = (TokenStatus) row[1];
            long count = ((Number) row[2]).longValue();
            long[] slot = doctorTodayCounts.computeIfAbsent(doctorId, key -> new long[2]);
            slot[0] += count;
            if (ACTIVE_DOCTOR_STATUSES.contains(status)) {
                slot[1] += count;
                doctorQueueActiveToday += count;
            }
        }
        Map<Long, long[]> branchDoctorToday = new HashMap<>(); // [total, active]
        for (Object[] row : queueTokenRepository.countByBranchAndStatusOnDate(today)) {
            Long branchId = ((Number) row[0]).longValue();
            TokenStatus status = (TokenStatus) row[1];
            long count = ((Number) row[2]).longValue();
            long[] slot = branchDoctorToday.computeIfAbsent(branchId, key -> new long[2]);
            slot[0] += count;
            if (ACTIVE_DOCTOR_STATUSES.contains(status)) {
                slot[1] += count;
            }
        }

        // ---- Service queues ----
        Map<Long, ServiceQueue> queuesById = new HashMap<>();
        for (ServiceQueue queue : serviceQueueRepository.findAll()) {
            queuesById.put(queue.getId(), queue);
        }
        Map<Long, ServiceQueueAcc> queueAccs = new LinkedHashMap<>();
        Map<Long, long[]> branchServiceRange = new HashMap<>(); // [issued, completed]
        long[] overallServiceWait = new long[2];
        long[] overallService = new long[2];
        for (Object[] row : serviceTokenRepository.findMetricsBetween(rangeFrom, rangeTo)) {
            Long queueId = ((Number) row[0]).longValue();
            ServiceTokenStatus status = (ServiceTokenStatus) row[2];
            Instant createdAt = (Instant) row[3];
            Instant calledAt = (Instant) row[4];
            Instant serviceStartedAt = (Instant) row[5];
            Instant completedAt = (Instant) row[6];
            ServiceQueue queue = queuesById.get(queueId);
            if (queue == null) {
                continue;
            }
            ServiceQueueAcc acc = queueAccs.computeIfAbsent(queueId, key -> new ServiceQueueAcc(queue));
            acc.issued++;
            switch (status) {
                case COMPLETED -> acc.completed++;
                case SKIPPED -> acc.skipped++;
                case CANCELLED -> acc.cancelled++;
                default -> {
                }
            }
            addSeconds(acc.wait, createdAt, calledAt);
            addSeconds(overallServiceWait, createdAt, calledAt);
            addSeconds(acc.service, serviceStartedAt, completedAt);
            addSeconds(overallService, serviceStartedAt, completedAt);
            Long branchId = queue.getBranch().getId();
            long[] branchSlot = branchServiceRange.computeIfAbsent(branchId, key -> new long[2]);
            branchSlot[0]++;
            if (status == ServiceTokenStatus.COMPLETED) {
                branchSlot[1]++;
            }
        }
        Map<Long, long[]> queueTodayCounts = new HashMap<>(); // [total, active]
        long serviceQueueActiveToday = 0;
        for (Object[] row : serviceTokenRepository.countByQueueAndStatusOnDate(today)) {
            Long queueId = ((Number) row[0]).longValue();
            ServiceTokenStatus status = (ServiceTokenStatus) row[1];
            long count = ((Number) row[2]).longValue();
            long[] slot = queueTodayCounts.computeIfAbsent(queueId, key -> new long[2]);
            slot[0] += count;
            if (ACTIVE_SERVICE_STATUSES.contains(status)) {
                slot[1] += count;
                serviceQueueActiveToday += count;
            }
        }
        Map<Long, long[]> branchServiceToday = new HashMap<>(); // [total, active]
        for (Object[] row : serviceTokenRepository.countByBranchAndStatusOnDate(today)) {
            Long branchId = ((Number) row[0]).longValue();
            ServiceTokenStatus status = (ServiceTokenStatus) row[1];
            long count = ((Number) row[2]).longValue();
            long[] slot = branchServiceToday.computeIfAbsent(branchId, key -> new long[2]);
            slot[0] += count;
            if (ACTIVE_SERVICE_STATUSES.contains(status)) {
                slot[1] += count;
            }
        }

        // ---- Department-wise patient counts ----
        List<AnalyticsDepartmentCount> departmentCounts = new ArrayList<>();
        for (Object[] row : appointmentRepository.summarizeByDepartmentBetween(rangeFrom, rangeTo,
                AppointmentStatus.COMPLETED)) {
            departmentCounts.add(new AnalyticsDepartmentCount(
                    ((Number) row[0]).longValue(),
                    (String) row[1],
                    ((Number) row[2]).longValue(),
                    (String) row[3],
                    (String) row[4],
                    ((Number) row[5]).longValue(),
                    ((Number) row[6]).longValue(),
                    ((Number) row[7]).longValue()));
        }

        // ---- Doctor workloads ----
        Map<Long, String[]> doctorDirectory = new HashMap<>();
        for (Object[] row : doctorRepository.findDirectoryRows()) {
            doctorDirectory.put(((Number) row[0]).longValue(),
                    new String[]{(String) row[1], (String) row[2], (String) row[3], (String) row[4]});
        }
        Map<Long, long[]> doctorAppointments = new HashMap<>(); // [appointments, completed, noShow]
        for (Object[] row : appointmentRepository.summarizeByDoctorBetween(rangeFrom, rangeTo,
                AppointmentStatus.COMPLETED, AppointmentStatus.NO_SHOW)) {
            doctorAppointments.put(((Number) row[0]).longValue(), new long[]{
                    ((Number) row[2]).longValue(),
                    ((Number) row[3]).longValue(),
                    ((Number) row[4]).longValue()});
        }
        Set<Long> activeDoctorIds = new HashSet<>();
        activeDoctorIds.addAll(doctorAppointments.keySet());
        activeDoctorIds.addAll(doctorTokensInRange.keySet());
        activeDoctorIds.addAll(doctorTodayCounts.keySet());
        List<AnalyticsDoctorWorkload> doctorWorkloads = new ArrayList<>();
        for (Long doctorId : activeDoctorIds) {
            String[] meta = doctorDirectory.get(doctorId);
            if (meta == null) {
                continue;
            }
            long[] appts = doctorAppointments.getOrDefault(doctorId, new long[3]);
            long[] tokensInRange = doctorTokensInRange.getOrDefault(doctorId, new long[1]);
            long[] todayCounts = doctorTodayCounts.getOrDefault(doctorId, new long[2]);
            doctorWorkloads.add(new AnalyticsDoctorWorkload(
                    doctorId,
                    meta[0],
                    meta[1],
                    meta[2],
                    meta[3],
                    appts[0],
                    appts[1],
                    appts[2],
                    tokensInRange[0],
                    todayCounts[0],
                    todayCounts[1],
                    averageMinutes(doctorConsult, doctorId)));
        }
        doctorWorkloads.sort(Comparator.comparingLong(AnalyticsDoctorWorkload::appointmentsInRange).reversed()
                .thenComparing(Comparator.comparingLong(AnalyticsDoctorWorkload::tokensInRange).reversed())
                .thenComparing(AnalyticsDoctorWorkload::doctorName, String.CASE_INSENSITIVE_ORDER));

        // ---- Peak hospital hours ----
        int[] appointmentsByHour = new int[24];
        for (LocalTime startTime : appointmentRepository.findStartTimesBetween(rangeFrom, rangeTo)) {
            if (startTime != null) {
                appointmentsByHour[startTime.getHour()]++;
            }
        }
        int[] checkInsByHour = new int[24];
        for (Instant checkedInAt : checkInRepository.findCheckInTimesBetween(rangeStart, rangeEndExclusive)) {
            if (checkedInAt != null) {
                checkInsByHour[checkedInAt.atZone(zone).getHour()]++;
            }
        }
        List<AnalyticsHourlyCount> peakHours = new ArrayList<>();
        Integer peakHour = null;
        int maxAppointments = 0;
        for (int hour = 0; hour < 24; hour++) {
            if (appointmentsByHour[hour] > 0 || checkInsByHour[hour] > 0) {
                peakHours.add(new AnalyticsHourlyCount(hour, appointmentsByHour[hour], checkInsByHour[hour]));
            }
            if (appointmentsByHour[hour] > maxAppointments) {
                maxAppointments = appointmentsByHour[hour];
                peakHour = hour;
            }
        }

        // ---- Branch-wise operational reports ----
        Map<Long, long[]> branchAppointments = new HashMap<>(); // [total, completed, cancelled, noShow]
        for (Object[] row : appointmentRepository.summarizeByBranchBetween(rangeFrom, rangeTo,
                AppointmentStatus.COMPLETED, AppointmentStatus.CANCELLED, AppointmentStatus.NO_SHOW)) {
            branchAppointments.put(((Number) row[0]).longValue(), new long[]{
                    ((Number) row[1]).longValue(),
                    ((Number) row[2]).longValue(),
                    ((Number) row[3]).longValue(),
                    ((Number) row[4]).longValue()});
        }
        List<Branch> branches = new ArrayList<>(branchRepository.findAll());
        branches.sort(Comparator.comparing(Branch::getName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Branch::getId));
        List<AnalyticsBranchReport> branchReports = new ArrayList<>();
        for (Branch branch : branches) {
            Long branchId = branch.getId();
            long[] appts = branchAppointments.getOrDefault(branchId, new long[4]);
            long[] doctorToday = branchDoctorToday.getOrDefault(branchId, new long[2]);
            long[] serviceToday = branchServiceToday.getOrDefault(branchId, new long[2]);
            long[] serviceRange = branchServiceRange.getOrDefault(branchId, new long[2]);
            branchReports.add(new AnalyticsBranchReport(
                    branchId,
                    branch.getName(),
                    branch.getHospital().getId(),
                    branch.getHospital().getName(),
                    appts[0],
                    appts[1],
                    appts[2],
                    appts[3],
                    doctorToday[1] + serviceToday[1],
                    serviceRange[0],
                    serviceRange[1],
                    averageMinutes(branchWait, branchId)));
        }

        // ---- Service queue volumes ----
        for (Map.Entry<Long, long[]> entry : queueTodayCounts.entrySet()) {
            if (!queueAccs.containsKey(entry.getKey())) {
                ServiceQueue queue = queuesById.get(entry.getKey());
                if (queue != null) {
                    queueAccs.put(queue.getId(), new ServiceQueueAcc(queue));
                }
            }
        }
        List<AnalyticsServiceQueueVolume> serviceVolumes = new ArrayList<>();
        for (ServiceQueueAcc acc : queueAccs.values()) {
            long activeToday = queueTodayCounts.getOrDefault(acc.queue.getId(), new long[2])[1];
            if (acc.issued == 0 && activeToday == 0) {
                continue;
            }
            ServiceQueue queue = acc.queue;
            serviceVolumes.add(new AnalyticsServiceQueueVolume(
                    queue.getId(),
                    queue.getName(),
                    queue.getCode(),
                    queue.getServiceType(),
                    queue.getBranch().getName(),
                    queue.getBranch().getHospital().getName(),
                    acc.issued,
                    acc.completed,
                    acc.skipped,
                    acc.cancelled,
                    activeToday,
                    averageSecondsMinutes(acc.service)));
        }
        serviceVolumes.sort(Comparator.comparing(AnalyticsServiceQueueVolume::branchName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(AnalyticsServiceQueueVolume::queueName, String.CASE_INSENSITIVE_ORDER));

        // ---- Audit trail ----
        User actor = userRepository.findByEmailIgnoreCase(actorEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
        long currentQueueSize = doctorQueueActiveToday + serviceQueueActiveToday;
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("from", rangeFrom.toString());
        details.put("to", rangeTo.toString());
        details.put("dailyAppointments", rangeTotal);
        details.put("completedConsultations", completed);
        details.put("pendingAppointments", pendingAppointments);
        details.put("currentQueueSize", currentQueueSize);
        auditService.record(actor, "ANALYTICS_VIEWED", "ANALYTICS", rangeFrom + ".." + rangeTo,
                details, ipAddress);

        return new AnalyticsOverviewResponse(
                rangeFrom,
                rangeTo,
                today,
                clock.instant(),
                totalPatients,
                newPatients,
                rangeTotal,
                completed,
                pendingAppointments,
                cancelled,
                noShow,
                noShowRate,
                currentQueueSize,
                doctorQueueActiveToday,
                serviceQueueActiveToday,
                averageSecondsMinutes(overallWait),
                averageSecondsMinutes(overallConsult),
                averageSecondsMinutes(overallServiceWait),
                averageSecondsMinutes(overallService),
                peakHour,
                List.copyOf(dailySeries),
                List.copyOf(departmentCounts),
                List.copyOf(doctorWorkloads),
                List.copyOf(peakHours),
                List.copyOf(branchReports),
                List.copyOf(serviceVolumes));
    }

    private static void addDuration(Map<Long, long[]> acc, Long key, Instant start, Instant end) {
        if (key == null || start == null || end == null) {
            return;
        }
        addSeconds(acc.computeIfAbsent(key, k -> new long[2]), start, end);
    }

    private static void addSeconds(long[] floor, Instant start, Instant end) {
        if (start == null || end == null) {
            return;
        }
        long seconds = Duration.between(start, end).getSeconds();
        if (seconds < 0) {
            return;
        }
        floor[0] += 1;
        floor[1] += seconds;
    }

    private static double averageMinutes(Map<Long, long[]> acc, Long key) {
        long[] slot = key == null ? null : acc.get(key);
        return slot == null ? 0.0 : averageSecondsMinutes(slot);
    }

    private static double averageSecondsMinutes(long[] acc) {
        return acc[0] == 0 ? 0.0 : round1(acc[1] / 60.0 / acc[0]);
    }

    private static double percentage(long part, long whole) {
        return whole == 0 ? 0.0 : round1(part * 100.0 / whole);
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private static final class ServiceQueueAcc {
        private final ServiceQueue queue;
        private long issued;
        private long completed;
        private long skipped;
        private long cancelled;
        private final long[] wait = new long[2];
        private final long[] service = new long[2];

        private ServiceQueueAcc(ServiceQueue queue) {
            this.queue = queue;
        }
    }
}
