package com.mediqueue.mediqueue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mediqueue.mediqueue.entity.Appointment;
import com.mediqueue.mediqueue.entity.AppointmentStatus;
import com.mediqueue.mediqueue.entity.CheckIn;
import com.mediqueue.mediqueue.entity.CheckInMethod;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.QueueToken;
import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.ServiceQueue;
import com.mediqueue.mediqueue.entity.ServiceToken;
import com.mediqueue.mediqueue.entity.ServiceTokenStatus;
import com.mediqueue.mediqueue.entity.ServiceType;
import com.mediqueue.mediqueue.entity.TokenSource;
import com.mediqueue.mediqueue.entity.TokenStatus;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.repository.AppointmentRepository;
import com.mediqueue.mediqueue.repository.AuditLogRepository;
import com.mediqueue.mediqueue.repository.BranchRepository;
import com.mediqueue.mediqueue.repository.CheckInRepository;
import com.mediqueue.mediqueue.repository.DepartmentRepository;
import com.mediqueue.mediqueue.repository.DoctorRepository;
import com.mediqueue.mediqueue.repository.DoctorScheduleRepository;
import com.mediqueue.mediqueue.repository.HospitalRepository;
import com.mediqueue.mediqueue.repository.NotificationRepository;
import com.mediqueue.mediqueue.repository.PatientRepository;
import com.mediqueue.mediqueue.repository.QueueEventRepository;
import com.mediqueue.mediqueue.repository.QueueTokenRepository;
import com.mediqueue.mediqueue.repository.ServiceQueueRepository;
import com.mediqueue.mediqueue.repository.ServiceTokenRepository;
import com.mediqueue.mediqueue.repository.UserRepository;
import com.mediqueue.mediqueue.security.TokenDenylistService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AnalyticsIntegrationTest {

    private static final String DOCTOR_PASSWORD = "Doctor123";
    private static final String DOCTOR1_EMAIL = "dr.vikram.mehta@mediqueue.test";
    private static final String DOCTOR2_EMAIL = "dr.sneha.iyer@mediqueue.test";
    private static final String PATIENT1_EMAIL = "asha.rao@example.com";
    private static final String PATIENT2_EMAIL = "rohan.shah@example.com";
    private static final String RECEPTION_EMAIL = "ravi.reception@mediqueue.test";
    private static final String STAFF_PASSWORD = "StaffPass123";
    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    // Monday 21 Dec 2026, 09:30 IST - fixed "today" for the service clock.
    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-21T04:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 21);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private HospitalRepository hospitalRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private DoctorScheduleRepository doctorScheduleRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private QueueTokenRepository queueTokenRepository;

    @Autowired
    private CheckInRepository checkInRepository;

    @Autowired
    private QueueEventRepository queueEventRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private ServiceQueueRepository serviceQueueRepository;

    @Autowired
    private ServiceTokenRepository serviceTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private TokenDenylistService tokenDenylistService;

    @MockitoBean
    private Clock clock;

    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        cleanUp();
        when(tokenDenylistService.isDenied(anyString())).thenReturn(false);
        when(clock.instant()).thenReturn(FIXED_INSTANT);
        when(clock.getZone()).thenReturn(ZONE);

        User admin = new User();
        admin.setEmail("admin@mediqueue.test");
        admin.setFullName("Test Admin");
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);
        admin.setPasswordHash(passwordEncoder.encode("AdminPass123"));
        userRepository.saveAndFlush(admin);
        adminToken = login("admin@mediqueue.test", "AdminPass123");
    }

    @AfterEach
    void tearDown() {
        cleanUp();
    }

    private void cleanUp() {
        notificationRepository.deleteAll();
        serviceTokenRepository.deleteAll();
        serviceQueueRepository.deleteAll();
        queueEventRepository.deleteAll();
        checkInRepository.deleteAll();
        queueTokenRepository.deleteAll();
        appointmentRepository.deleteAll();
        doctorScheduleRepository.deleteAll();
        doctorRepository.deleteAll();
        departmentRepository.deleteAll();
        branchRepository.deleteAll();
        hospitalRepository.deleteAll();
        auditLogRepository.deleteAll();
        patientRepository.deleteAll();
        userRepository.deleteAll();
    }

    // ---- helpers ----

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }

    private String registerPatient(String fullName, String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("fullName", fullName, "email", email, "password", "Patient123"))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }

    private String seedStaffAndLogin(Role role, String email, String fullName) throws Exception {
        User staff = new User();
        staff.setEmail(email);
        staff.setFullName(fullName);
        staff.setRole(role);
        staff.setEnabled(true);
        staff.setPasswordHash(passwordEncoder.encode(STAFF_PASSWORD));
        userRepository.saveAndFlush(staff);
        return login(email, STAFF_PASSWORD);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private JsonNode readBody(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode createHospital(String name, String code) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/hospitals")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", name, "code", code, "city", "Pune",
                                "phone", "020-4000 1234", "email", "contact@sunrisehospital.test"))))
                .andExpect(status().isCreated())
                .andReturn();
        return readBody(result);
    }

    private JsonNode createBranch(long hospitalId, String name, String code) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/hospitals/{hospitalId}/branches", hospitalId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", name, "code", code, "city", "Pune"))))
                .andExpect(status().isCreated())
                .andReturn();
        return readBody(result);
    }

    private JsonNode createDepartment(long branchId, String name, String code) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/branches/{branchId}/departments", branchId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", name, "code", code, "description", "Fictional department"))))
                .andExpect(status().isCreated())
                .andReturn();
        return readBody(result);
    }

    private JsonNode createDoctor(long departmentId, String fullName, String email, String specialization,
                                  String phone, String registrationNumber) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("fullName", fullName);
        body.put("email", email);
        body.put("phone", phone);
        body.put("password", DOCTOR_PASSWORD);
        body.put("departmentId", departmentId);
        body.put("specialization", specialization);
        body.put("qualification", "MBBS, MD");
        body.put("registrationNumber", registrationNumber);
        body.put("experienceYears", 12);
        body.put("consultationFee", 750.00);
        body.put("consultationDurationMinutes", 20);
        body.put("bio", "Fictional doctor bio.");
        MvcResult result = mockMvc.perform(post("/api/admin/doctors")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isCreated())
                .andReturn();
        return readBody(result);
    }

    private JsonNode createSchedule(long doctorId, int dayOfWeek, String startTime, String endTime,
                                    int slotDuration, int maxTokens) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("dayOfWeek", dayOfWeek);
        body.put("startTime", startTime);
        body.put("endTime", endTime);
        body.put("slotDurationMinutes", slotDuration);
        body.put("maxTokens", maxTokens);
        MvcResult result = mockMvc.perform(post("/api/admin/doctors/{doctorId}/schedules", doctorId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isCreated())
                .andReturn();
        return readBody(result);
    }

    private Appointment seedAppointment(long patientId, long doctorId, long scheduleId, LocalDate date,
                                        String startTime, String endTime, AppointmentStatus status) {
        Appointment appointment = new Appointment();
        appointment.setPatient(patientRepository.findById(patientId).orElseThrow());
        appointment.setDoctor(doctorRepository.findById(doctorId).orElseThrow());
        appointment.setSchedule(doctorScheduleRepository.findById(scheduleId).orElseThrow());
        appointment.setAppointmentDate(date);
        appointment.setStartTime(LocalTime.parse(startTime));
        appointment.setEndTime(LocalTime.parse(endTime));
        appointment.setStatus(status);
        appointment.setReason("Seeded analytics visit");
        return appointmentRepository.saveAndFlush(appointment);
    }

    private QueueToken seedDoctorToken(long doctorId, long patientId, LocalDate date, int sequence, String tokenNumber,
                                       TokenStatus status, Instant checkedInAt, Instant calledAt,
                                       Instant consultationStartedAt, Instant consultationCompletedAt) {
        QueueToken token = new QueueToken();
        token.setDoctor(doctorRepository.findById(doctorId).orElseThrow());
        token.setPatient(patientRepository.findById(patientId).orElseThrow());
        token.setTokenDate(date);
        token.setSequenceNumber(sequence);
        token.setTokenNumber(tokenNumber);
        token.setSource(TokenSource.WALK_IN);
        token.setStatus(status);
        token.setCheckedInAt(checkedInAt);
        token.setCalledAt(calledAt);
        token.setConsultationStartedAt(consultationStartedAt);
        token.setConsultationCompletedAt(consultationCompletedAt);
        return queueTokenRepository.saveAndFlush(token);
    }

    private void seedCheckIn(QueueToken token, Instant checkedInAt) {
        CheckIn checkIn = new CheckIn();
        checkIn.setToken(token);
        checkIn.setPatient(token.getPatient());
        checkIn.setDoctor(token.getDoctor());
        checkIn.setMethod(CheckInMethod.RECEPTION_MANUAL);
        checkIn.setCheckedInAt(checkedInAt);
        checkInRepository.saveAndFlush(checkIn);
    }

    private ServiceQueue seedServiceQueue(long branchId, ServiceType type, String name, String code,
                                          int avgMinutes) {
        ServiceQueue queue = new ServiceQueue();
        queue.setBranch(branchRepository.findById(branchId).orElseThrow());
        queue.setServiceType(type);
        queue.setName(name);
        queue.setCode(code);
        queue.setAvgServiceMinutes(avgMinutes);
        queue.setEnabled(true);
        return serviceQueueRepository.saveAndFlush(queue);
    }

    private ServiceToken seedServiceToken(ServiceQueue queue, long patientId, LocalDate date, int sequence,
                                          String tokenNumber, String serviceName, ServiceTokenStatus status,
                                          Instant calledAt, Instant serviceStartedAt, Instant completedAt) {
        ServiceToken token = new ServiceToken();
        token.setQueue(queue);
        token.setPatient(patientRepository.findById(patientId).orElseThrow());
        token.setTokenDate(date);
        token.setSequenceNumber(sequence);
        token.setTokenNumber(tokenNumber);
        token.setServiceName(serviceName);
        token.setStatus(status);
        token.setCalledAt(calledAt);
        token.setServiceStartedAt(serviceStartedAt);
        token.setCompletedAt(completedAt);
        return serviceTokenRepository.saveAndFlush(token);
    }

    private void overrideCreatedAt(String table, long id, Instant instant) {
        jdbcTemplate.update("update " + table + " set created_at = ? where id = ?",
                OffsetDateTime.ofInstant(instant, ZoneOffset.UTC), id);
    }

    private long patientIdByEmail(String email) {
        User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        return patientRepository.findByUserId(user.getId()).orElseThrow().getId();
    }

    private static Instant ist(int year, int month, int day, int hour, int minute) {
        return LocalDate.of(year, month, day).atTime(LocalTime.of(hour, minute)).atZone(ZONE).toInstant();
    }

    /** Seeds the full analytics fixture and returns tokens/ids needed by tests. */
    private Map<String, String> seedAnalyticsFixture() throws Exception {
        JsonNode hospital = createHospital("Sunrise Hospital", "SUNRISE");
        long hospitalId = hospital.get("id").asLong();
        long branchMain = createBranch(hospitalId, "Main Branch", "MAIN").get("id").asLong();
        long branchNorth = createBranch(hospitalId, "North Branch", "NORTH").get("id").asLong();
        long deptCardio = createDepartment(branchMain, "Cardiology", "CARDIO").get("id").asLong();
        long deptOrtho = createDepartment(branchNorth, "Orthopedics", "ORTHO").get("id").asLong();
        long doctor1 = createDoctor(deptCardio, "Dr. Vikram Mehta", DOCTOR1_EMAIL, "Cardiology",
                "9876501001", "REG-1001").get("id").asLong();
        long doctor2 = createDoctor(deptOrtho, "Dr. Sneha Iyer", DOCTOR2_EMAIL, "Orthopedics",
                "9876501002", "REG-2002").get("id").asLong();
        long schedule1 = createSchedule(doctor1, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        long schedule2 = createSchedule(doctor2, 1, "09:00", "12:00", 20, 6).get("id").asLong();

        String patient1Token = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String patient2Token = registerPatient("Rohan Shah", PATIENT2_EMAIL);
        long patient1 = patientIdByEmail(PATIENT1_EMAIL);
        long patient2 = patientIdByEmail(PATIENT2_EMAIL);
        Instant registrationInstant = ist(2026, 12, 20, 9, 0);
        overrideCreatedAt("patients", patient1, registrationInstant);
        overrideCreatedAt("patients", patient2, registrationInstant);

        // Appointments in range 15..21 Dec 2026: A (21st, COMPLETED), B (21st, BOOKED),
        // C (20th, COMPLETED), D (19th, NO_SHOW). Outside range: E (22nd, CANCELLED), F (24th, BOOKED).
        seedAppointment(patient1, doctor1, schedule1, TODAY, "09:00", "09:20", AppointmentStatus.COMPLETED);
        seedAppointment(patient2, doctor1, schedule1, TODAY, "10:00", "10:20", AppointmentStatus.BOOKED);
        seedAppointment(patient1, doctor2, schedule2, LocalDate.of(2026, 12, 20), "10:00", "10:20",
                AppointmentStatus.COMPLETED);
        seedAppointment(patient2, doctor2, schedule2, LocalDate.of(2026, 12, 19), "15:00", "15:20",
                AppointmentStatus.NO_SHOW);
        seedAppointment(patient1, doctor1, schedule1, LocalDate.of(2026, 12, 22), "09:00", "09:20",
                AppointmentStatus.CANCELLED);
        seedAppointment(patient2, doctor2, schedule2, LocalDate.of(2026, 12, 24), "11:00", "11:20",
                AppointmentStatus.BOOKED);

        // Doctor queue tokens: 3 for doctor 1 (2 active today, 1 completed yesterday), 1 completed today for doctor 2.
        seedDoctorToken(doctor1, patient1, TODAY, 1, "T-001", TokenStatus.WAITING, null, null, null, null);
        QueueToken checkedInToday = seedDoctorToken(doctor1, patient2, TODAY, 2, "T-002", TokenStatus.CHECKED_IN,
                ist(2026, 12, 21, 9, 0), ist(2026, 12, 21, 9, 5), null, null);
        QueueToken completedYesterday = seedDoctorToken(doctor1, patient1, LocalDate.of(2026, 12, 20), 1, "T-001",
                TokenStatus.COMPLETED, ist(2026, 12, 20, 9, 0), ist(2026, 12, 20, 9, 5),
                ist(2026, 12, 20, 9, 10), ist(2026, 12, 20, 9, 30));
        seedDoctorToken(doctor2, patient1, TODAY, 1, "T-001", TokenStatus.COMPLETED,
                ist(2026, 12, 21, 10, 0), ist(2026, 12, 21, 10, 5),
                ist(2026, 12, 21, 10, 30), ist(2026, 12, 21, 10, 50));
        seedCheckIn(checkedInToday, ist(2026, 12, 21, 9, 0));
        seedCheckIn(completedYesterday, ist(2026, 12, 20, 9, 0));

        // Service queues: lab in Main Branch (2 tokens today: 1 active, 1 completed) and pharmacy in North Branch.
        ServiceQueue lab = seedServiceQueue(branchMain, ServiceType.LABORATORY, "Lab Kothrud", "LAB-1", 10);
        ServiceQueue pharmacy = seedServiceQueue(branchNorth, ServiceType.PHARMACY, "Pharmacy North", "PHARM-1", 8);
        ServiceToken labWaiting = seedServiceToken(lab, patient1, TODAY, 1, "L-001", "Complete blood count",
                ServiceTokenStatus.WAITING, null, null, null);
        ServiceToken labCompleted = seedServiceToken(lab, patient2, TODAY, 2, "L-002", "Lipid profile",
                ServiceTokenStatus.COMPLETED, ist(2026, 12, 21, 9, 35), ist(2026, 12, 21, 9, 40),
                ist(2026, 12, 21, 9, 55));
        ServiceToken pharmacyCancelled = seedServiceToken(pharmacy, patient1, LocalDate.of(2026, 12, 19), 1, "P-001",
                "Paracetamol 500mg", ServiceTokenStatus.CANCELLED, ist(2026, 12, 19, 9, 2), null, null);
        overrideCreatedAt("service_tokens", labWaiting.getId(), ist(2026, 12, 21, 9, 0));
        overrideCreatedAt("service_tokens", labCompleted.getId(), ist(2026, 12, 21, 9, 30));
        overrideCreatedAt("service_tokens", pharmacyCancelled.getId(), ist(2026, 12, 19, 9, 0));

        Map<String, String> tokens = new HashMap<>();
        tokens.put("admin", adminToken);
        tokens.put("patient", patient1Token);
        tokens.put("patient2", patient2Token);
        tokens.put("doctor", login(DOCTOR1_EMAIL, DOCTOR_PASSWORD));
        tokens.put("reception", seedStaffAndLogin(Role.RECEPTIONIST, RECEPTION_EMAIL, "Ravi Reception"));
        return tokens;
    }

    // ---- tests ----

    @Test
    void adminGetsRuleBasedOverviewFromRealDatabaseRows() throws Exception {
        Map<String, String> tokens = seedAnalyticsFixture();

        mockMvc.perform(get("/api/admin/analytics/overview")
                        .param("from", "2026-12-15")
                        .param("to", "2026-12-21")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokens.get("admin"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-12-15"))
                .andExpect(jsonPath("$.to").value("2026-12-21"))
                .andExpect(jsonPath("$.generatedFor").value("2026-12-21"))
                .andExpect(jsonPath("$.generatedAt").value("2026-12-21T04:00:00Z"))
                .andExpect(jsonPath("$.totalRegisteredPatients").value(2))
                .andExpect(jsonPath("$.newPatientsInRange").value(2))
                .andExpect(jsonPath("$.dailyAppointments").value(4))
                .andExpect(jsonPath("$.completedConsultations").value(2))
                .andExpect(jsonPath("$.pendingAppointments").value(2))
                .andExpect(jsonPath("$.cancelledAppointments").value(0))
                .andExpect(jsonPath("$.noShowAppointments").value(1))
                .andExpect(jsonPath("$.noShowRate").value(33.3))
                .andExpect(jsonPath("$.doctorQueueActiveToday").value(2))
                .andExpect(jsonPath("$.serviceQueueActiveToday").value(1))
                .andExpect(jsonPath("$.currentQueueSize").value(3))
                .andExpect(jsonPath("$.averageWaitingTimeMinutes").value(20.0))
                .andExpect(jsonPath("$.averageConsultationMinutes").value(20.0))
                .andExpect(jsonPath("$.averageServiceWaitMinutes").value(3.5))
                .andExpect(jsonPath("$.averageServiceMinutes").value(15.0))
                .andExpect(jsonPath("$.peakHour").value(10))
                // daily series: 7 points, 19th has 1 no-show, 20th 1 completed, 21st completed+booked
                .andExpect(jsonPath("$.dailySeries", hasSize(7)))
                .andExpect(jsonPath("$.dailySeries[0].date").value("2026-12-15"))
                .andExpect(jsonPath("$.dailySeries[0].total").value(0))
                .andExpect(jsonPath("$.dailySeries[4].date").value("2026-12-19"))
                .andExpect(jsonPath("$.dailySeries[4].noShow").value(1))
                .andExpect(jsonPath("$.dailySeries[5].completed").value(1))
                .andExpect(jsonPath("$.dailySeries[6].total").value(2))
                .andExpect(jsonPath("$.dailySeries[6].completed").value(1))
                .andExpect(jsonPath("$.dailySeries[6].booked").value(1))
                // department-wise patient counts
                .andExpect(jsonPath("$.departmentWisePatients", hasSize(2)))
                .andExpect(jsonPath("$.departmentWisePatients[0].departmentName").value("Cardiology"))
                .andExpect(jsonPath("$.departmentWisePatients[0].appointmentCount").value(2))
                .andExpect(jsonPath("$.departmentWisePatients[0].distinctPatients").value(2))
                .andExpect(jsonPath("$.departmentWisePatients[0].completedCount").value(1))
                .andExpect(jsonPath("$.departmentWisePatients[1].departmentName").value("Orthopedics"))
                .andExpect(jsonPath("$.departmentWisePatients[1].appointmentCount").value(2))
                .andExpect(jsonPath("$.departmentWisePatients[1].distinctPatients").value(2))
                // doctor workloads
                .andExpect(jsonPath("$.doctorWorkloads", hasSize(2)))
                .andExpect(jsonPath("$.doctorWorkloads[0].doctorName").value("Dr. Vikram Mehta"))
                .andExpect(jsonPath("$.doctorWorkloads[0].appointmentsInRange").value(2))
                .andExpect(jsonPath("$.doctorWorkloads[0].completed").value(1))
                .andExpect(jsonPath("$.doctorWorkloads[0].tokensInRange").value(3))
                .andExpect(jsonPath("$.doctorWorkloads[0].tokensToday").value(2))
                .andExpect(jsonPath("$.doctorWorkloads[0].activeInQueueToday").value(2))
                .andExpect(jsonPath("$.doctorWorkloads[0].averageConsultationMinutes").value(20.0))
                .andExpect(jsonPath("$.doctorWorkloads[1].doctorName").value("Dr. Sneha Iyer"))
                .andExpect(jsonPath("$.doctorWorkloads[1].noShow").value(1))
                .andExpect(jsonPath("$.doctorWorkloads[1].tokensInRange").value(1))
                .andExpect(jsonPath("$.doctorWorkloads[1].activeInQueueToday").value(0))
                // peak hospital hours
                .andExpect(jsonPath("$.peakHours", hasSize(3)))
                .andExpect(jsonPath("$.peakHours[0].hour").value(9))
                .andExpect(jsonPath("$.peakHours[0].appointmentCount").value(1))
                .andExpect(jsonPath("$.peakHours[0].checkInCount").value(2))
                .andExpect(jsonPath("$.peakHours[1].hour").value(10))
                .andExpect(jsonPath("$.peakHours[1].appointmentCount").value(2))
                .andExpect(jsonPath("$.peakHours[2].hour").value(15))
                // branch-wise reports
                .andExpect(jsonPath("$.branchReports", hasSize(2)))
                .andExpect(jsonPath("$.branchReports[0].branchName").value("Main Branch"))
                .andExpect(jsonPath("$.branchReports[0].hospitalName").value("Sunrise Hospital"))
                .andExpect(jsonPath("$.branchReports[0].appointmentsInRange").value(2))
                .andExpect(jsonPath("$.branchReports[0].completed").value(1))
                .andExpect(jsonPath("$.branchReports[0].activeTokensToday").value(3))
                .andExpect(jsonPath("$.branchReports[0].serviceTokensInRange").value(2))
                .andExpect(jsonPath("$.branchReports[0].completedServices").value(1))
                .andExpect(jsonPath("$.branchReports[0].averageWaitingTimeMinutes").value(10.0))
                .andExpect(jsonPath("$.branchReports[1].branchName").value("North Branch"))
                .andExpect(jsonPath("$.branchReports[1].noShow").value(1))
                .andExpect(jsonPath("$.branchReports[1].activeTokensToday").value(0))
                .andExpect(jsonPath("$.branchReports[1].serviceTokensInRange").value(1))
                .andExpect(jsonPath("$.branchReports[1].completedServices").value(0))
                .andExpect(jsonPath("$.branchReports[1].averageWaitingTimeMinutes").value(30.0))
                // service queue volumes
                .andExpect(jsonPath("$.serviceQueueVolumes", hasSize(2)))
                .andExpect(jsonPath("$.serviceQueueVolumes[0].queueName").value("Lab Kothrud"))
                .andExpect(jsonPath("$.serviceQueueVolumes[0].queueCode").value("LAB-1"))
                .andExpect(jsonPath("$.serviceQueueVolumes[0].serviceType").value("LABORATORY"))
                .andExpect(jsonPath("$.serviceQueueVolumes[0].issuedInRange").value(2))
                .andExpect(jsonPath("$.serviceQueueVolumes[0].completed").value(1))
                .andExpect(jsonPath("$.serviceQueueVolumes[0].activeToday").value(1))
                .andExpect(jsonPath("$.serviceQueueVolumes[0].averageServiceMinutes").value(15.0))
                .andExpect(jsonPath("$.serviceQueueVolumes[1].queueName").value("Pharmacy North"))
                .andExpect(jsonPath("$.serviceQueueVolumes[1].issuedInRange").value(1))
                .andExpect(jsonPath("$.serviceQueueVolumes[1].cancelled").value(1))
                .andExpect(jsonPath("$.serviceQueueVolumes[1].activeToday").value(0));

        // Viewing the report is written to the audit trail.
        MvcResult auditResult = mockMvc.perform(get("/api/admin/audit-logs")
                        .param("action", "ANALYTICS_VIEWED")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokens.get("admin"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].action").value("ANALYTICS_VIEWED"))
                .andExpect(jsonPath("$.content[0].userEmail").value("admin@mediqueue.test"))
                .andExpect(jsonPath("$.content[0].entityType").value("ANALYTICS"))
                .andExpect(jsonPath("$.content[0].entityId").value("2026-12-15..2026-12-21"))
                .andReturn();
        JsonNode audit = readBody(auditResult).get("content").get(0);
        assertThat(audit.get("details").asText())
                .contains("\"from\":\"2026-12-15\"")
                .contains("\"to\":\"2026-12-21\"")
                .contains("\"dailyAppointments\":4")
                .contains("\"completedConsultations\":2")
                .contains("\"pendingAppointments\":2")
                .contains("\"currentQueueSize\":3");
    }

    @Test
    void overviewDefaultsToTheLastSevenDaysAndHonoursNarrowerRanges() throws Exception {
        Map<String, String> tokens = seedAnalyticsFixture();

        // No params -> 7-day window ending on the fixed "today".
        mockMvc.perform(get("/api/admin/analytics/overview")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokens.get("admin"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-12-15"))
                .andExpect(jsonPath("$.to").value("2026-12-21"))
                .andExpect(jsonPath("$.dailySeries", hasSize(7)))
                .andExpect(jsonPath("$.dailyAppointments").value(4));

        // Single-day range excludes the other days but keeps live/pending metrics today-based.
        mockMvc.perform(get("/api/admin/analytics/overview")
                        .param("from", "2026-12-20")
                        .param("to", "2026-12-20")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokens.get("admin"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailySeries", hasSize(1)))
                .andExpect(jsonPath("$.dailyAppointments").value(1))
                .andExpect(jsonPath("$.completedConsultations").value(1))
                .andExpect(jsonPath("$.noShowAppointments").value(0))
                .andExpect(jsonPath("$.pendingAppointments").value(2))
                .andExpect(jsonPath("$.currentQueueSize").value(3))
                .andExpect(jsonPath("$.peakHour").value(10))
                .andExpect(jsonPath("$.departmentWisePatients", hasSize(1)))
                .andExpect(jsonPath("$.departmentWisePatients[0].departmentName").value("Orthopedics"))
                .andExpect(jsonPath("$.serviceQueueVolumes", hasSize(1)))
                .andExpect(jsonPath("$.serviceQueueVolumes[0].queueCode").value("LAB-1"))
                .andExpect(jsonPath("$.serviceQueueVolumes[0].issuedInRange").value(0))
                .andExpect(jsonPath("$.serviceQueueVolumes[0].activeToday").value(1));

        // Future-only range with no activity returns an empty but well-formed report.
        // Today-based live metrics (queue size, doctor tokens today, pending) stay populated.
        mockMvc.perform(get("/api/admin/analytics/overview")
                        .param("from", "2026-12-25")
                        .param("to", "2026-12-27")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokens.get("admin"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyAppointments").value(0))
                .andExpect(jsonPath("$.dailySeries", hasSize(3)))
                .andExpect(jsonPath("$.peakHour", nullValue()))
                .andExpect(jsonPath("$.peakHours", hasSize(0)))
                .andExpect(jsonPath("$.departmentWisePatients", hasSize(0)))
                .andExpect(jsonPath("$.doctorWorkloads", hasSize(2)))
                .andExpect(jsonPath("$.doctorWorkloads[0].appointmentsInRange").value(0))
                .andExpect(jsonPath("$.doctorWorkloads[0].tokensInRange").value(0))
                .andExpect(jsonPath("$.serviceQueueVolumes", hasSize(1)))
                .andExpect(jsonPath("$.serviceQueueVolumes[0].queueCode").value("LAB-1"))
                .andExpect(jsonPath("$.serviceQueueVolumes[0].issuedInRange").value(0))
                .andExpect(jsonPath("$.serviceQueueVolumes[0].activeToday").value(1))
                .andExpect(jsonPath("$.currentQueueSize").value(3));
    }

    @Test
    void overviewValidatesRangeParameters() throws Exception {
        Map<String, String> tokens = seedAnalyticsFixture();
        String auth = bearer(tokens.get("admin"));

        mockMvc.perform(get("/api/admin/analytics/overview")
                        .param("from", "2026-12-22").param("to", "2026-12-21")
                        .header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The start date must be on or before the end date."));

        mockMvc.perform(get("/api/admin/analytics/overview")
                        .param("from", "2025-12-01").param("to", "2026-12-21")
                        .header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("at most 366 days")));

        mockMvc.perform(get("/api/admin/analytics/overview")
                        .param("from", "not-a-date")
                        .header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("from")));
    }

    @Test
    void overviewIsRestrictedToAdministrators() throws Exception {
        Map<String, String> tokens = seedAnalyticsFixture();

        mockMvc.perform(get("/api/admin/analytics/overview"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/analytics/overview")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokens.get("patient"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/analytics/overview")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokens.get("doctor"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/analytics/overview")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokens.get("reception"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/analytics/overview")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokens.get("admin"))))
                .andExpect(status().isOk());

        // Only the successful admin call is audited.
        mockMvc.perform(get("/api/admin/audit-logs")
                        .param("action", "ANALYTICS_VIEWED")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokens.get("admin"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));
    }
}
