package com.mediqueue.mediqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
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

import com.mediqueue.mediqueue.dto.AnalyticsBranchReport;
import com.mediqueue.mediqueue.dto.AnalyticsDepartmentCount;
import com.mediqueue.mediqueue.dto.AnalyticsDoctorWorkload;
import com.mediqueue.mediqueue.dto.AnalyticsHourlyCount;
import com.mediqueue.mediqueue.dto.AnalyticsOverviewResponse;
import com.mediqueue.mediqueue.dto.AnalyticsServiceQueueVolume;
import com.mediqueue.mediqueue.entity.AppointmentStatus;
import com.mediqueue.mediqueue.entity.Branch;
import com.mediqueue.mediqueue.entity.Hospital;
import com.mediqueue.mediqueue.entity.ServiceQueue;
import com.mediqueue.mediqueue.entity.ServiceTokenStatus;
import com.mediqueue.mediqueue.entity.ServiceType;
import com.mediqueue.mediqueue.entity.TokenStatus;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.exception.BadRequestException;
import com.mediqueue.mediqueue.repository.AppointmentRepository;
import com.mediqueue.mediqueue.repository.BranchRepository;
import com.mediqueue.mediqueue.repository.CheckInRepository;
import com.mediqueue.mediqueue.repository.DoctorRepository;
import com.mediqueue.mediqueue.repository.PatientRepository;
import com.mediqueue.mediqueue.repository.QueueTokenRepository;
import com.mediqueue.mediqueue.repository.ServiceQueueRepository;
import com.mediqueue.mediqueue.repository.ServiceTokenRepository;
import com.mediqueue.mediqueue.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AnalyticsServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    // Monday 21 Dec 2026, 09:30 IST
    private static final Instant NOW = Instant.parse("2026-12-21T04:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 21);
    private static final String ADMIN_EMAIL = "admin@mediqueue.test";
    private static final String IP = "10.0.0.7";

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private QueueTokenRepository queueTokenRepository;

    @Mock
    private ServiceTokenRepository serviceTokenRepository;

    @Mock
    private CheckInRepository checkInRepository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private DoctorRepository doctorRepository;

    @Mock
    private BranchRepository branchRepository;

    @Mock
    private ServiceQueueRepository serviceQueueRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

    private AnalyticsService service;
    private User admin;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZONE);
        service = new AnalyticsService(appointmentRepository, queueTokenRepository, serviceTokenRepository,
                checkInRepository, patientRepository, doctorRepository, branchRepository, serviceQueueRepository,
                userRepository, auditService, clock);
        admin = new User();
        admin.setEmail(ADMIN_EMAIL);
        admin.setFullName("Test Admin");
        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(admin));
    }

    private Hospital hospital(long id, String name) {
        Hospital hospital = new Hospital();
        hospital.setName(name);
        ReflectionTestUtils.setField(hospital, "id", id);
        return hospital;
    }

    private Branch branch(long id, String name, Hospital hospital) {
        Branch branch = new Branch();
        branch.setName(name);
        branch.setHospital(hospital);
        ReflectionTestUtils.setField(branch, "id", id);
        return branch;
    }

    private ServiceQueue queue(long id, String name, String code, ServiceType type, Branch branch) {
        ServiceQueue queue = new ServiceQueue();
        queue.setName(name);
        queue.setCode(code);
        queue.setServiceType(type);
        queue.setBranch(branch);
        queue.setEnabled(true);
        ReflectionTestUtils.setField(queue, "id", id);
        return queue;
    }

    private static Instant ist(int year, int month, int day, int hour, int minute) {
        return LocalDate.of(year, month, day).atTime(LocalTime.of(hour, minute)).atZone(ZONE).toInstant();
    }

    private void stubFullDataset() {
        Hospital hospital = hospital(1L, "Sunrise Hospital");
        Branch main = branch(10L, "Main Branch", hospital);
        Branch north = branch(20L, "North Branch", hospital);
        ServiceQueue lab = queue(100L, "Lab Kothrud", "LAB-1", ServiceType.LABORATORY, main);
        ServiceQueue pharmacy = queue(200L, "Pharmacy Main", "PHARM-1", ServiceType.PHARMACY, north);

        when(appointmentRepository.countByDateAndStatusBetween(LocalDate.of(2026, 12, 15), TODAY)).thenReturn(List.of(
                new Object[]{LocalDate.of(2026, 12, 19), AppointmentStatus.CANCELLED, 1L},
                new Object[]{LocalDate.of(2026, 12, 20), AppointmentStatus.COMPLETED, 2L},
                new Object[]{TODAY, AppointmentStatus.BOOKED, 1L},
                new Object[]{TODAY, AppointmentStatus.NO_SHOW, 1L}));
        when(appointmentRepository.countByStatusAndAppointmentDateGreaterThanEqual(AppointmentStatus.BOOKED, TODAY))
                .thenReturn(3L);
        when(patientRepository.count()).thenReturn(25L);
        when(patientRepository.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(any(), any())).thenReturn(4L);

        // (doctorId, branchId, tokenDate, status, checkedInAt, calledAt, consultationStartedAt, consultationCompletedAt)
        when(queueTokenRepository.findMetricsBetween(LocalDate.of(2026, 12, 15), TODAY)).thenReturn(List.of(
                new Object[]{1L, 10L, TODAY, TokenStatus.IN_CONSULTATION,
                        ist(2026, 12, 21, 9, 0), ist(2026, 12, 21, 9, 5), ist(2026, 12, 21, 9, 15), null},
                new Object[]{2L, 20L, LocalDate.of(2026, 12, 20), TokenStatus.COMPLETED,
                        ist(2026, 12, 20, 9, 0), ist(2026, 12, 20, 9, 5), ist(2026, 12, 20, 9, 10),
                        ist(2026, 12, 20, 9, 30)},
                new Object[]{1L, 10L, LocalDate.of(2026, 12, 18), TokenStatus.SKIPPED,
                        null, ist(2026, 12, 18, 9, 5), null, null}));

        when(queueTokenRepository.countByDoctorAndStatusOnDate(TODAY)).thenReturn(List.of(
                new Object[]{1L, TokenStatus.WAITING, 1L},
                new Object[]{1L, TokenStatus.IN_CONSULTATION, 1L},
                new Object[]{2L, TokenStatus.COMPLETED, 1L},
                new Object[]{2L, TokenStatus.CANCELLED, 1L}));
        when(queueTokenRepository.countByBranchAndStatusOnDate(TODAY)).thenReturn(List.of(
                new Object[]{10L, TokenStatus.WAITING, 1L},
                new Object[]{10L, TokenStatus.IN_CONSULTATION, 1L},
                new Object[]{20L, TokenStatus.COMPLETED, 1L},
                new Object[]{20L, TokenStatus.CANCELLED, 1L}));

        when(appointmentRepository.summarizeByDepartmentBetween(LocalDate.of(2026, 12, 15), TODAY,
                AppointmentStatus.COMPLETED)).thenReturn(List.of(
                new Object[]{101L, "Cardiology", 10L, "Main Branch", "Sunrise Hospital", 3L, 2L, 1L},
                new Object[]{102L, "Orthopedics", 20L, "North Branch", "Sunrise Hospital", 2L, 2L, 1L}));

        when(doctorRepository.findDirectoryRows()).thenReturn(List.of(
                new Object[]{1L, "Dr. Vikram Mehta", "Cardiology", "Cardiology", "Main Branch"},
                new Object[]{2L, "Dr. Sneha Iyer", "Orthopedics", "Orthopedics", "North Branch"}));
        when(appointmentRepository.summarizeByDoctorBetween(LocalDate.of(2026, 12, 15), TODAY,
                AppointmentStatus.COMPLETED, AppointmentStatus.NO_SHOW)).thenReturn(List.of(
                new Object[]{1L, "Cardiology", 3L, 1L, 0L},
                new Object[]{2L, "Orthopedics", 2L, 1L, 1L}));

        when(appointmentRepository.findStartTimesBetween(LocalDate.of(2026, 12, 15), TODAY)).thenReturn(List.of(
                LocalTime.of(9, 0), LocalTime.of(9, 0), LocalTime.of(9, 30), LocalTime.of(10, 0),
                LocalTime.of(11, 0)));
        when(checkInRepository.findCheckInTimesBetween(any(), any())).thenReturn(List.of(
                ist(2026, 12, 21, 9, 0),
                ist(2026, 12, 20, 9, 0),
                ist(2026, 12, 20, 11, 30)));

        when(serviceQueueRepository.findAll()).thenReturn(List.of(lab, pharmacy));
        // (queueId, tokenDate, status, createdAt, calledAt, serviceStartedAt, completedAt)
        when(serviceTokenRepository.findMetricsBetween(LocalDate.of(2026, 12, 15), TODAY)).thenReturn(List.of(
                new Object[]{100L, TODAY, ServiceTokenStatus.COMPLETED,
                        ist(2026, 12, 21, 9, 0), ist(2026, 12, 21, 9, 5), ist(2026, 12, 21, 9, 10),
                        ist(2026, 12, 21, 9, 25)},
                new Object[]{100L, LocalDate.of(2026, 12, 20), ServiceTokenStatus.WAITING,
                        ist(2026, 12, 20, 9, 0), null, null, null},
                new Object[]{200L, LocalDate.of(2026, 12, 19), ServiceTokenStatus.SKIPPED,
                        ist(2026, 12, 19, 9, 0), ist(2026, 12, 19, 9, 2), null, null}));
        when(serviceTokenRepository.countByQueueAndStatusOnDate(TODAY)).thenReturn(List.of(
                new Object[]{100L, ServiceTokenStatus.WAITING, 1L},
                new Object[]{100L, ServiceTokenStatus.COMPLETED, 1L},
                new Object[]{200L, ServiceTokenStatus.CANCELLED, 1L}));
        when(serviceTokenRepository.countByBranchAndStatusOnDate(TODAY)).thenReturn(List.of(
                new Object[]{10L, ServiceTokenStatus.WAITING, 1L},
                new Object[]{10L, ServiceTokenStatus.COMPLETED, 1L},
                new Object[]{20L, ServiceTokenStatus.CANCELLED, 1L}));

        when(appointmentRepository.summarizeByBranchBetween(LocalDate.of(2026, 12, 15), TODAY,
                AppointmentStatus.COMPLETED, AppointmentStatus.CANCELLED, AppointmentStatus.NO_SHOW))
                .thenReturn(List.of(
                        new Object[]{10L, 3L, 1L, 1L, 0L},
                        new Object[]{20L, 2L, 1L, 0L, 1L}));
        when(branchRepository.findAll()).thenReturn(List.of(north, main));
    }

    @Test
    void getOverview_computesAllRuleBasedMetricsFromRepositoryRows() {
        stubFullDataset();

        AnalyticsOverviewResponse overview = service.getOverview(ADMIN_EMAIL,
                LocalDate.of(2026, 12, 15), TODAY, IP);

        assertThat(overview.from()).isEqualTo(LocalDate.of(2026, 12, 15));
        assertThat(overview.to()).isEqualTo(TODAY);
        assertThat(overview.generatedFor()).isEqualTo(TODAY);
        assertThat(overview.generatedAt()).isEqualTo(NOW);

        // Headline appointment and patient metrics
        assertThat(overview.totalRegisteredPatients()).isEqualTo(25);
        assertThat(overview.newPatientsInRange()).isEqualTo(4);
        assertThat(overview.dailyAppointments()).isEqualTo(5);
        assertThat(overview.completedConsultations()).isEqualTo(2);
        assertThat(overview.pendingAppointments()).isEqualTo(3);
        assertThat(overview.cancelledAppointments()).isEqualTo(1);
        assertThat(overview.noShowAppointments()).isEqualTo(1);
        assertThat(overview.noShowRate()).isEqualTo(33.3);

        // Daily series spans every day of the range, including quiet days
        assertThat(overview.dailySeries()).hasSize(7);
        assertThat(overview.dailySeries().get(0).date()).isEqualTo(LocalDate.of(2026, 12, 15));
        assertThat(overview.dailySeries().get(0).total()).isZero();
        assertThat(overview.dailySeries().get(4).date()).isEqualTo(LocalDate.of(2026, 12, 19));
        assertThat(overview.dailySeries().get(4).cancelled()).isEqualTo(1);
        assertThat(overview.dailySeries().get(5).completed()).isEqualTo(2);
        assertThat(overview.dailySeries().get(6).booked()).isEqualTo(1);
        assertThat(overview.dailySeries().get(6).noShow()).isEqualTo(1);

        // Live queue snapshot and durations
        assertThat(overview.doctorQueueActiveToday()).isEqualTo(2);
        assertThat(overview.serviceQueueActiveToday()).isEqualTo(1);
        assertThat(overview.currentQueueSize()).isEqualTo(3);
        assertThat(overview.averageWaitingTimeMinutes()).isEqualTo(12.5);
        assertThat(overview.averageConsultationMinutes()).isEqualTo(20.0);
        assertThat(overview.averageServiceWaitMinutes()).isEqualTo(3.5);
        assertThat(overview.averageServiceMinutes()).isEqualTo(15.0);

        // Peak hospital hours
        assertThat(overview.peakHour()).isEqualTo(9);
        assertThat(overview.peakHours()).containsExactly(
                new AnalyticsHourlyCount(9, 3, 2),
                new AnalyticsHourlyCount(10, 1, 0),
                new AnalyticsHourlyCount(11, 1, 1));

        // Department-wise patient counts
        assertThat(overview.departmentWisePatients()).hasSize(2);
        assertThat(overview.departmentWisePatients().get(0)).isEqualTo(new AnalyticsDepartmentCount(
                101L, "Cardiology", 10L, "Main Branch", "Sunrise Hospital", 3, 2, 1));

        // Doctor workloads (sorted by appointments, then tokens)
        assertThat(overview.doctorWorkloads()).hasSize(2);
        AnalyticsDoctorWorkload first = overview.doctorWorkloads().get(0);
        assertThat(first).isEqualTo(new AnalyticsDoctorWorkload(1L, "Dr. Vikram Mehta", "Cardiology",
                "Cardiology", "Main Branch", 3, 1, 0, 2, 2, 2, 0.0));
        AnalyticsDoctorWorkload second = overview.doctorWorkloads().get(1);
        assertThat(second).isEqualTo(new AnalyticsDoctorWorkload(2L, "Dr. Sneha Iyer", "Orthopedics",
                "Orthopedics", "North Branch", 2, 1, 1, 1, 2, 0, 20.0));

        // Branch-wise reports (sorted by branch name)
        assertThat(overview.branchReports()).hasSize(2);
        assertThat(overview.branchReports().get(0)).isEqualTo(new AnalyticsBranchReport(
                10L, "Main Branch", 1L, "Sunrise Hospital", 3, 1, 1, 0, 3, 2, 1, 15.0));
        assertThat(overview.branchReports().get(1)).isEqualTo(new AnalyticsBranchReport(
                20L, "North Branch", 1L, "Sunrise Hospital", 2, 1, 0, 1, 0, 1, 0, 10.0));

        // Service queue volumes
        assertThat(overview.serviceQueueVolumes()).containsExactly(
                new AnalyticsServiceQueueVolume(100L, "Lab Kothrud", "LAB-1", ServiceType.LABORATORY,
                        "Main Branch", "Sunrise Hospital", 2, 1, 0, 0, 1, 15.0),
                new AnalyticsServiceQueueVolume(200L, "Pharmacy Main", "PHARM-1", ServiceType.PHARMACY,
                        "North Branch", "Sunrise Hospital", 1, 0, 1, 0, 0, 0.0));

        // Audit trail recorded for the admin report view
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> details = ArgumentCaptor.forClass(Map.class);
        org.mockito.Mockito.verify(auditService).record(eq(admin), eq("ANALYTICS_VIEWED"), eq("ANALYTICS"),
                eq("2026-12-15..2026-12-21"), details.capture(), eq(IP));
        assertThat(details.getValue()).containsEntry("from", "2026-12-15")
                .containsEntry("to", "2026-12-21")
                .containsEntry("dailyAppointments", 5L)
                .containsEntry("completedConsultations", 2L)
                .containsEntry("pendingAppointments", 3L)
                .containsEntry("currentQueueSize", 3L);
    }

    @Test
    void getOverview_defaultsToTheLastSevenDaysEndingToday() {
        AnalyticsOverviewResponse overview = service.getOverview(ADMIN_EMAIL, null, null, IP);

        assertThat(overview.from()).isEqualTo(LocalDate.of(2026, 12, 15));
        assertThat(overview.to()).isEqualTo(TODAY);
        assertThat(overview.dailySeries()).hasSize(7);
        verify(auditService).record(eq(admin), eq("ANALYTICS_VIEWED"), eq("ANALYTICS"),
                eq("2026-12-15..2026-12-21"), anyMap(), eq(IP));
    }

    @Test
    void getOverview_defaultsFromRelativeToAnExplicitToDate() {
        AnalyticsOverviewResponse overview = service.getOverview(ADMIN_EMAIL, null,
                LocalDate.of(2026, 12, 10), IP);

        assertThat(overview.from()).isEqualTo(LocalDate.of(2026, 12, 4));
        assertThat(overview.to()).isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(overview.dailySeries()).hasSize(7);
    }

    @Test
    void getOverview_returnsZerosAndEmptyBreakdownsWhenThereIsNoData() {
        AnalyticsOverviewResponse overview = service.getOverview(ADMIN_EMAIL, TODAY, TODAY, IP);

        assertThat(overview.totalRegisteredPatients()).isZero();
        assertThat(overview.dailyAppointments()).isZero();
        assertThat(overview.pendingAppointments()).isZero();
        assertThat(overview.noShowRate()).isZero();
        assertThat(overview.currentQueueSize()).isZero();
        assertThat(overview.averageWaitingTimeMinutes()).isZero();
        assertThat(overview.averageConsultationMinutes()).isZero();
        assertThat(overview.averageServiceWaitMinutes()).isZero();
        assertThat(overview.averageServiceMinutes()).isZero();
        assertThat(overview.peakHour()).isNull();
        assertThat(overview.peakHours()).isEmpty();
        assertThat(overview.departmentWisePatients()).isEmpty();
        assertThat(overview.doctorWorkloads()).isEmpty();
        assertThat(overview.branchReports()).isEmpty();
        assertThat(overview.serviceQueueVolumes()).isEmpty();
        assertThat(overview.dailySeries()).hasSize(1);
        verify(auditService).record(eq(admin), eq("ANALYTICS_VIEWED"), eq("ANALYTICS"), eq("2026-12-21..2026-12-21"),
                anyMap(), eq(IP));
    }

    @Test
    void getOverview_rejectsAnInvertedRange() {
        assertThatThrownBy(() -> service.getOverview(ADMIN_EMAIL,
                LocalDate.of(2026, 12, 22), LocalDate.of(2026, 12, 21), IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("The start date must be on or before the end date.");
        verify(auditService, never()).record(any(), eq("ANALYTICS_VIEWED"), any(), any(), anyMap(), any());
    }

    @Test
    void getOverview_rejectsRangesLongerThanTheMaximumSpan() {
        assertThatThrownBy(() -> service.getOverview(ADMIN_EMAIL, TODAY.minusDays(366), TODAY, IP))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("The report range can span at most 366 days.");
        verify(auditService, never()).record(any(), eq("ANALYTICS_VIEWED"), any(), any(), anyMap(), any());
    }

    @Test
    void getOverview_acceptsTheMaximumSpanInclusive() {
        List<Object[]> empty = new ArrayList<>();
        when(appointmentRepository.countByDateAndStatusBetween(any(), any())).thenReturn(empty);

        AnalyticsOverviewResponse overview = service.getOverview(ADMIN_EMAIL, TODAY.minusDays(365), TODAY, IP);

        assertThat(overview.dailySeries()).hasSize(366);
        verify(auditService).record(eq(admin), eq("ANALYTICS_VIEWED"), eq("ANALYTICS"), any(), anyMap(), eq(IP));
    }
}
