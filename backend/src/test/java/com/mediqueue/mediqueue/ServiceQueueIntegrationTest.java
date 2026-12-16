package com.mediqueue.mediqueue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mediqueue.mediqueue.entity.AuditLog;
import com.mediqueue.mediqueue.entity.Notification;
import com.mediqueue.mediqueue.entity.NotificationType;
import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.ServiceQueue;
import com.mediqueue.mediqueue.entity.ServiceType;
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
class ServiceQueueIntegrationTest {

    private static final String DOCTOR_PASSWORD = "Doctor123";
    private static final String DOCTOR1_EMAIL = "dr.vikram.mehta@mediqueue.test";
    private static final String PATIENT1_EMAIL = "asha.rao@example.com";
    private static final String PATIENT2_EMAIL = "rohan.shah@example.com";
    private static final String LAB_EMAIL = "neha.lab@mediqueue.test";
    private static final String PHARMACY_EMAIL = "arjun.pharmacy@mediqueue.test";
    private static final String STAFF_PASSWORD = "StaffPass123";
    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    // Monday 21 Dec 2026, 09:30 IST - the fixed "today" used by the service clock.
    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-21T04:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 21);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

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
        notificationRepository.deleteAll();
        serviceTokenRepository.deleteAll();
        serviceQueueRepository.deleteAll();
        queueEventRepository.deleteAll();
        checkInRepository.deleteAll();
        queueTokenRepository.deleteAll();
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

    private JsonNode createDoctor(long departmentId, String fullName, String email) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("fullName", fullName);
        body.put("email", email);
        body.put("phone", "9876501001");
        body.put("password", DOCTOR_PASSWORD);
        body.put("departmentId", departmentId);
        body.put("specialization", "Cardiology");
        body.put("qualification", "MBBS, MD");
        body.put("registrationNumber", "REG-1001");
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

    /** Creates hospital -> branch -> department and returns {hospitalId, branchId, departmentId}. */
    private long[] createCareChain() throws Exception {
        JsonNode hospital = createHospital("Sunrise Hospital", "SUNRISE");
        JsonNode branch = createBranch(hospital.get("id").asLong(), "Main Branch", "MAIN");
        JsonNode department = createDepartment(branch.get("id").asLong(), "Cardiology", "CARDIO");
        return new long[]{hospital.get("id").asLong(), branch.get("id").asLong(), department.get("id").asLong()};
    }

    private JsonNode book(String patientToken, long doctorId, long scheduleId, LocalDate date,
                          String startTime) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("doctorId", doctorId);
        body.put("scheduleId", scheduleId);
        body.put("appointmentDate", date.toString());
        body.put("startTime", startTime);
        body.put("reason", "Service order test visit");
        MvcResult result = mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isCreated())
                .andReturn();
        return readBody(result);
    }

    private long seedServiceQueue(long branchId, ServiceType type, String name, String code, int avgMinutes) {
        ServiceQueue queue = new ServiceQueue();
        queue.setBranch(branchRepository.findById(branchId).orElseThrow());
        queue.setServiceType(type);
        queue.setName(name);
        queue.setCode(code);
        queue.setAvgServiceMinutes(avgMinutes);
        queue.setEnabled(true);
        return serviceQueueRepository.saveAndFlush(queue).getId();
    }

    private long patientIdByEmail(String email) {
        User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        return patientRepository.findByUserId(user.getId()).orElseThrow().getId();
    }

    private JsonNode createOrder(String doctorToken, long patientId, String serviceType, String serviceName,
                                 String notes) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("patientId", patientId);
        body.put("serviceType", serviceType);
        body.put("serviceName", serviceName);
        if (notes != null) {
            body.put("notes", notes);
        }
        MvcResult result = mockMvc.perform(postJson("/api/doctor/service-orders", doctorToken, body))
                .andExpect(status().isCreated())
                .andReturn();
        return readBody(result);
    }

    private MockHttpServletRequestBuilder postJson(String url, String token, Object body) throws Exception {
        MockHttpServletRequestBuilder builder = post(url).contentType(MediaType.APPLICATION_JSON)
                .content(json(body));
        if (token != null) {
            builder.header(HttpHeaders.AUTHORIZATION, bearer(token));
        }
        return builder;
    }

    private MockHttpServletRequestBuilder authedPost(String url, String token, Object... uriVars) {
        return post(url, uriVars).header(HttpHeaders.AUTHORIZATION, bearer(token));
    }

    private List<String> auditActions() {
        return auditLogRepository.findAll().stream().map(AuditLog::getAction).toList();
    }

    private List<NotificationType> notificationTypesFor(String email) {
        Long userId = userRepository.findByEmailIgnoreCase(email).orElseThrow().getId();
        return notificationRepository
                .findByUserId(userId, PageRequest.of(0, 100, Sort.by(Sort.Order.desc("createdAt"),
                        Sort.Order.desc("id"))))
                .getContent().stream()
                .map(Notification::getType)
                .toList();
    }

    private JsonNode findToken(JsonNode array, String tokenNumber) {
        for (JsonNode node : array) {
            if (tokenNumber.equals(node.get("tokenNumber").asText())) {
                return node;
            }
        }
        return null;
    }

    // ---- tests ----

    @Test
    void doctorCreatesLabAndPharmacyOrders_withContextValidationAndNotifications() throws Exception {
        long[] chain = createCareChain();
        long doctorId = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long mondaySchedule = createSchedule(doctorId, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        registerPatient("Rohan Shah", PATIENT2_EMAIL);
        String doctorToken = login(DOCTOR1_EMAIL, DOCTOR_PASSWORD);
        long ashaId = patientIdByEmail(PATIENT1_EMAIL);
        long rohanId = patientIdByEmail(PATIENT2_EMAIL);
        book(ashaToken, doctorId, mondaySchedule, TODAY, "09:40");
        long labQueueId = seedServiceQueue(chain[1], ServiceType.LABORATORY,
                "Central Laboratory - Sample Collection", "LAB-1", 8);
        long pharmacyQueueId = seedServiceQueue(chain[1], ServiceType.PHARMACY,
                "Main Pharmacy Counter", "PHARM-1", 6);

        // Context exposes the doctor's branch queues and patients with an appointment.
        mockMvc.perform(get("/api/doctor/service-orders/context")
                        .header(HttpHeaders.AUTHORIZATION, bearer(doctorToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.doctorName").value("Dr. Vikram Mehta"))
                .andExpect(jsonPath("$.departmentName").value("Cardiology"))
                .andExpect(jsonPath("$.branchName").value("Main Branch"))
                .andExpect(jsonPath("$.hospitalName").value("Sunrise Hospital"))
                .andExpect(jsonPath("$.laboratoryQueue.queueId").value(labQueueId))
                .andExpect(jsonPath("$.laboratoryQueue.queueName")
                        .value("Central Laboratory - Sample Collection"))
                .andExpect(jsonPath("$.laboratoryQueue.queueCode").value("LAB-1"))
                .andExpect(jsonPath("$.laboratoryQueue.averageServiceMinutes").value(8))
                .andExpect(jsonPath("$.pharmacyQueue.queueId").value(pharmacyQueueId))
                .andExpect(jsonPath("$.pharmacyQueue.queueCode").value("PHARM-1"))
                .andExpect(jsonPath("$.pharmacyQueue.averageServiceMinutes").value(6))
                .andExpect(jsonPath("$.patients", hasSize(1)))
                .andExpect(jsonPath("$.patients[0].patientId").value(ashaId))
                .andExpect(jsonPath("$.patients[0].patientName").value("Asha Rao"))
                .andExpect(jsonPath("$.patients[0].lastAppointmentDate").value("2026-12-21"))
                .andExpect(jsonPath("$.patients[0].lastAppointmentStatus").value("BOOKED"));

        // Laboratory order: trimmed service name, linked appointment, L-001 sequence.
        JsonNode labOrder = createOrder(doctorToken, ashaId, "LABORATORY", "  Complete Blood Count  ",
                "  Fasting sample  ");
        assertThat(labOrder.get("tokenNumber").asText()).isEqualTo("L-001");
        assertThat(labOrder.get("sequenceNumber").asInt()).isEqualTo(1);
        assertThat(labOrder.get("status").asText()).isEqualTo("WAITING");
        assertThat(labOrder.get("tokenId").asLong()).isPositive();
        assertThat(labOrder.get("queueId").asLong()).isEqualTo(labQueueId);
        assertThat(labOrder.get("queueName").asText()).isEqualTo("Central Laboratory - Sample Collection");
        assertThat(labOrder.get("queueCode").asText()).isEqualTo("LAB-1");
        assertThat(labOrder.get("serviceType").asText()).isEqualTo("LABORATORY");
        assertThat(labOrder.get("branchName").asText()).isEqualTo("Main Branch");
        assertThat(labOrder.get("hospitalName").asText()).isEqualTo("Sunrise Hospital");
        assertThat(labOrder.get("patientId").asLong()).isEqualTo(ashaId);
        assertThat(labOrder.get("patientName").asText()).isEqualTo("Asha Rao");
        assertThat(labOrder.get("serviceName").asText()).isEqualTo("Complete Blood Count");
        assertThat(labOrder.get("notes").asText()).isEqualTo("Fasting sample");
        assertThat(labOrder.get("doctorName").asText()).isEqualTo("Dr. Vikram Mehta");
        assertThat(labOrder.get("appointmentId").asLong()).isPositive();
        assertThat(labOrder.get("tokenDate").asText()).isEqualTo("2026-12-21");
        assertThat(labOrder.get("callCount").asInt()).isZero();
        assertThat(labOrder.get("calledAt").isNull()).isTrue();

        // Pharmacy queue keeps its own independent P-001 sequence.
        JsonNode pharmacyOrder = createOrder(doctorToken, ashaId, "PHARMACY", "Paracetamol 650mg", null);
        assertThat(pharmacyOrder.get("tokenNumber").asText()).isEqualTo("P-001");
        assertThat(pharmacyOrder.get("sequenceNumber").asInt()).isEqualTo(1);
        assertThat(pharmacyOrder.get("queueId").asLong()).isEqualTo(pharmacyQueueId);
        assertThat(pharmacyOrder.get("serviceType").asText()).isEqualTo("PHARMACY");
        assertThat(pharmacyOrder.get("notes").isNull()).isTrue();

        // A second lab order continues the lab sequence.
        JsonNode secondLabOrder = createOrder(doctorToken, ashaId, "LABORATORY", "Lipid Profile", null);
        assertThat(secondLabOrder.get("tokenNumber").asText()).isEqualTo("L-002");

        // Validation and business rules.
        mockMvc.perform(postJson("/api/doctor/service-orders", doctorToken, Map.of(
                        "patientId", rohanId, "serviceType", "LABORATORY", "serviceName", "Blood Sugar")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("You can only create service orders for patients who have an appointment with you."));
        mockMvc.perform(postJson("/api/doctor/service-orders", doctorToken, Map.of(
                        "patientId", 999999, "serviceType", "LABORATORY", "serviceName", "Blood Sugar")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Patient not found."));
        mockMvc.perform(postJson("/api/doctor/service-orders", doctorToken, Map.of(
                        "patientId", ashaId, "serviceType", "LABORATORY", "serviceName", "   ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.serviceName").value("Service name is required."));

        // Doctor's order history lists all three orders, newest first.
        mockMvc.perform(get("/api/doctor/service-orders").header(HttpHeaders.AUTHORIZATION, bearer(doctorToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].tokenNumber").value("L-002"))
                .andExpect(jsonPath("$[1].tokenNumber").value("P-001"))
                .andExpect(jsonPath("$[2].tokenNumber").value("L-001"));

        // The patient was notified for every order and can see them in her inbox
        // (newest first, followed by the booking and welcome notifications).
        mockMvc.perform(get("/api/notifications").param("size", "20")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(5)))
                .andExpect(jsonPath("$.content[0].type").value("SERVICE_TOKEN_ISSUED"))
                .andExpect(jsonPath("$.content[0].category").value("SERVICE"))
                .andExpect(jsonPath("$.content[0].link").value("/patient/service-tokens"))
                .andExpect(jsonPath("$.content[0].title").value("Laboratory token issued — L-002"))
                .andExpect(jsonPath("$.content[1].title").value("Pharmacy token issued — P-001"))
                .andExpect(jsonPath("$.content[2].title").value("Laboratory token issued — L-001"))
                .andExpect(jsonPath("$.content[3].type").value("APPOINTMENT_BOOKED"))
                .andExpect(jsonPath("$.content[4].type").value("WELCOME"));
        assertThat(notificationTypesFor(PATIENT1_EMAIL).stream()
                .filter(type -> "SERVICE".equals(type.category())).toList())
                .containsExactly(NotificationType.SERVICE_TOKEN_ISSUED,
                        NotificationType.SERVICE_TOKEN_ISSUED, NotificationType.SERVICE_TOKEN_ISSUED);
        assertThat(auditActions()).contains("SERVICE_TOKEN_ISSUED");
    }

    @Test
    void labStaffFlow_callsRecallsStartsCompletesAndSkips_withPatientTracking() throws Exception {
        long[] chain = createCareChain();
        long doctorId = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long mondaySchedule = createSchedule(doctorId, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String rohanToken = registerPatient("Rohan Shah", PATIENT2_EMAIL);
        String doctorToken = login(DOCTOR1_EMAIL, DOCTOR_PASSWORD);
        String labToken = seedStaffAndLogin(Role.LAB_STAFF, LAB_EMAIL, "Neha Lab");
        long ashaId = patientIdByEmail(PATIENT1_EMAIL);
        long rohanId = patientIdByEmail(PATIENT2_EMAIL);
        book(ashaToken, doctorId, mondaySchedule, TODAY, "09:40");
        book(rohanToken, doctorId, mondaySchedule, TODAY, "10:00");
        long labQueueId = seedServiceQueue(chain[1], ServiceType.LABORATORY,
                "Central Laboratory - Sample Collection", "LAB-1", 8);
        createOrder(doctorToken, ashaId, "LABORATORY", "Complete Blood Count", "Fasting sample");
        createOrder(doctorToken, rohanId, "LABORATORY", "Blood Sugar", null);

        // Staff board summarises the queue before any calls.
        mockMvc.perform(get("/api/lab/queue").header(HttpHeaders.AUTHORIZATION, bearer(labToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenDate").value("2026-12-21"))
                .andExpect(jsonPath("$.queues", hasSize(1)))
                .andExpect(jsonPath("$.queues[0].queueId").value(labQueueId))
                .andExpect(jsonPath("$.queues[0].queueName").value("Central Laboratory - Sample Collection"))
                .andExpect(jsonPath("$.queues[0].queueCode").value("LAB-1"))
                .andExpect(jsonPath("$.queues[0].serviceType").value("LABORATORY"))
                .andExpect(jsonPath("$.queues[0].averageServiceMinutes").value(8))
                .andExpect(jsonPath("$.queues[0].waiting").value(2))
                .andExpect(jsonPath("$.queues[0].called").value(0))
                .andExpect(jsonPath("$.queues[0].total").value(2));

        mockMvc.perform(get("/api/lab/queue/{queueId}", labQueueId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(labToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.queueId").value(labQueueId))
                .andExpect(jsonPath("$.averageServiceMinutes").value(8))
                .andExpect(jsonPath("$.tokenDate").value("2026-12-21"))
                .andExpect(jsonPath("$.canCallNext").value(true))
                .andExpect(jsonPath("$.canRecall").value(false))
                .andExpect(jsonPath("$.canSkip").value(false))
                .andExpect(jsonPath("$.canStartService").value(false))
                .andExpect(jsonPath("$.canCompleteService").value(false))
                .andExpect(jsonPath("$.waitingQueue", hasSize(2)))
                .andExpect(jsonPath("$.waitingQueue[0].tokenNumber").value("L-001"))
                .andExpect(jsonPath("$.waitingQueue[0].patientName").value("Asha Rao"))
                .andExpect(jsonPath("$.waitingQueue[0].serviceName").value("Complete Blood Count"))
                .andExpect(jsonPath("$.waitingQueue[0].notes").value("Fasting sample"))
                .andExpect(jsonPath("$.waitingQueue[0].doctorName").value("Dr. Vikram Mehta"))
                .andExpect(jsonPath("$.waitingQueue[1].tokenNumber").value("L-002"))
                .andExpect(jsonPath("$.snapshot.type").value("SERVICE_QUEUE_UPDATED"))
                .andExpect(jsonPath("$.snapshot.counts.waiting").value(2))
                .andExpect(jsonPath("$.snapshot.called", nullValue()));

        // Call next -> L-001 is called.
        mockMvc.perform(authedPost("/api/lab/queue/{queueId}/call-next", labToken, labQueueId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.called.tokenNumber").value("L-001"))
                .andExpect(jsonPath("$.called.status").value("CALLED"))
                .andExpect(jsonPath("$.called.callCount").value(1))
                .andExpect(jsonPath("$.called.calledAt", notNullValue()))
                .andExpect(jsonPath("$.waitingQueue", hasSize(1)))
                .andExpect(jsonPath("$.waitingQueue[0].tokenNumber").value("L-002"))
                .andExpect(jsonPath("$.canCallNext").value(false))
                .andExpect(jsonPath("$.canRecall").value(true))
                .andExpect(jsonPath("$.canSkip").value(true))
                .andExpect(jsonPath("$.canStartService").value(true))
                .andExpect(jsonPath("$.canCompleteService").value(false));

        // Patient tracking: Asha is called, Rohan is one patient (8 minutes) behind.
        MvcResult ashaView = mockMvc.perform(get("/api/patients/me/service-tokens")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].tokenNumber").value("L-001"))
                .andExpect(jsonPath("$[0].status").value("CALLED"))
                .andExpect(jsonPath("$[0].activeInQueue").value(true))
                .andExpect(jsonPath("$[0].patientsAhead").value(0))
                .andExpect(jsonPath("$[0].estimatedWaitMinutes").value(0))
                .andExpect(jsonPath("$[0].positionLabel")
                        .value("Your token has been called. Please proceed to the counter."))
                .andExpect(jsonPath("$[0].serviceType").value("LABORATORY"))
                .andExpect(jsonPath("$[0].queueName").value("Central Laboratory - Sample Collection"))
                .andExpect(jsonPath("$[0].doctorName").value("Dr. Vikram Mehta"))
                .andReturn();
        assertThat(ashaView.getResponse().getContentAsString()).doesNotContain("Rohan", PATIENT2_EMAIL);

        mockMvc.perform(get("/api/patients/me/service-tokens")
                        .header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].tokenNumber").value("L-002"))
                .andExpect(jsonPath("$[0].status").value("WAITING"))
                .andExpect(jsonPath("$[0].activeInQueue").value(true))
                .andExpect(jsonPath("$[0].patientsAhead").value(1))
                .andExpect(jsonPath("$[0].estimatedWaitMinutes").value(8))
                .andExpect(jsonPath("$[0].averageServiceMinutes").value(8))
                .andExpect(jsonPath("$[0].positionLabel").value("1 patient ahead of you."));

        // Recall increments the call counter.
        mockMvc.perform(authedPost("/api/lab/queue/{queueId}/recall", labToken, labQueueId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.called.tokenNumber").value("L-001"))
                .andExpect(jsonPath("$.called.callCount").value(2))
                .andExpect(jsonPath("$.snapshot.called.callCount").value(2));

        mockMvc.perform(get("/api/notifications").param("size", "20")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(5)))
                .andExpect(jsonPath("$.content[0].type").value("SERVICE_TOKEN_RECALLED"))
                .andExpect(jsonPath("$.content[0].category").value("SERVICE"))
                .andExpect(jsonPath("$.content[0].title").value("Laboratory token recalled — L-001"))
                .andExpect(jsonPath("$.content[1].type").value("SERVICE_TOKEN_CALLED"))
                .andExpect(jsonPath("$.content[2].type").value("SERVICE_TOKEN_ISSUED"))
                .andExpect(jsonPath("$.content[3].type").value("APPOINTMENT_BOOKED"))
                .andExpect(jsonPath("$.content[4].type").value("WELCOME"));

        // Start service -> IN_SERVICE.
        mockMvc.perform(authedPost("/api/lab/queue/{queueId}/start-service", labToken, labQueueId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inService.tokenNumber").value("L-001"))
                .andExpect(jsonPath("$.inService.status").value("IN_SERVICE"))
                .andExpect(jsonPath("$.inService.serviceStartedAt", notNullValue()))
                .andExpect(jsonPath("$.called", nullValue()))
                .andExpect(jsonPath("$.canCompleteService").value(true))
                .andExpect(jsonPath("$.canCallNext").value(false))
                .andExpect(jsonPath("$.canStartService").value(false))
                .andExpect(jsonPath("$.canRecall").value(false))
                .andExpect(jsonPath("$.canSkip").value(false))
                .andExpect(jsonPath("$.snapshot.inService.tokenNumber").value("L-001"))
                .andExpect(jsonPath("$.snapshot.called", nullValue()))
                .andExpect(jsonPath("$.snapshot.counts.inService").value(1))
                .andExpect(jsonPath("$.snapshot.counts.waiting").value(1));

        // Complete service -> COMPLETED and the queue moves on.
        mockMvc.perform(authedPost("/api/lab/queue/{queueId}/complete-service", labToken, labQueueId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inService", nullValue()))
                .andExpect(jsonPath("$.canCallNext").value(true))
                .andExpect(jsonPath("$.canCompleteService").value(false))
                .andExpect(jsonPath("$.recentlyClosed[0].tokenNumber").value("L-001"))
                .andExpect(jsonPath("$.recentlyClosed[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$.recentlyClosed[0].closeReason").value("Service completed"))
                .andExpect(jsonPath("$.recentlyClosed[0].completedAt", notNullValue()))
                .andExpect(jsonPath("$.snapshot.inService", nullValue()))
                .andExpect(jsonPath("$.snapshot.counts.completed").value(1))
                .andExpect(jsonPath("$.snapshot.counts.waiting").value(1));

        mockMvc.perform(get("/api/patients/me/service-tokens")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$[0].activeInQueue").value(false))
                .andExpect(jsonPath("$[0].patientsAhead", nullValue()))
                .andExpect(jsonPath("$[0].positionLabel").value("Service completed."));

        mockMvc.perform(get("/api/patients/me/service-tokens")
                        .header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].patientsAhead").value(0))
                .andExpect(jsonPath("$[0].estimatedWaitMinutes").value(0))
                .andExpect(jsonPath("$[0].positionLabel").value("You are next in line."));

        // Call L-002, then skip with a trimmed custom reason.
        mockMvc.perform(authedPost("/api/lab/queue/{queueId}/call-next", labToken, labQueueId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.called.tokenNumber").value("L-002"));
        mockMvc.perform(postJson("/api/lab/queue/" + labQueueId + "/skip",
                        labToken, Map.of("reason", "  Patient stepped out  ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.called", nullValue()))
                .andExpect(jsonPath("$.waitingQueue", hasSize(0)))
                .andExpect(jsonPath("$.canCallNext").value(false))
                .andExpect(jsonPath("$.recentlyClosed[0].tokenNumber").value("L-002"))
                .andExpect(jsonPath("$.recentlyClosed[0].status").value("SKIPPED"))
                .andExpect(jsonPath("$.recentlyClosed[0].closeReason").value("Patient stepped out"))
                .andExpect(jsonPath("$.recentlyClosed[1].tokenNumber").value("L-001"))
                .andExpect(jsonPath("$.snapshot.counts.skipped").value(1))
                .andExpect(jsonPath("$.snapshot.counts.completed").value(1))
                .andExpect(jsonPath("$.snapshot.counts.total").value(2));

        // Notifications trail for both patients (booking + welcome notifications are older entries).
        mockMvc.perform(get("/api/notifications").param("size", "20")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(6)))
                .andExpect(jsonPath("$.content[0].type").value("SERVICE_TOKEN_COMPLETED"))
                .andExpect(jsonPath("$.content[0].title").value("Laboratory service completed"))
                .andExpect(jsonPath("$.content[5].type").value("WELCOME"));
        mockMvc.perform(get("/api/notifications").param("size", "20")
                        .header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(5)))
                .andExpect(jsonPath("$.content[0].type").value("SERVICE_TOKEN_SKIPPED"))
                .andExpect(jsonPath("$.content[0].title").value("Laboratory token skipped — L-002"))
                .andExpect(jsonPath("$.content[4].type").value("WELCOME"));

        assertThat(auditActions()).contains("SERVICE_TOKEN_ISSUED", "SERVICE_TOKEN_CALLED",
                "SERVICE_TOKEN_RECALLED", "SERVICE_STARTED", "SERVICE_COMPLETED", "SERVICE_TOKEN_SKIPPED");
    }

    @Test
    void staffCancelAndErrorPaths_roleMatrixAndIndependentQueues() throws Exception {
        long[] chain = createCareChain();
        long doctorId = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long mondaySchedule = createSchedule(doctorId, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String rohanToken = registerPatient("Rohan Shah", PATIENT2_EMAIL);
        String doctorToken = login(DOCTOR1_EMAIL, DOCTOR_PASSWORD);
        String labToken = seedStaffAndLogin(Role.LAB_STAFF, LAB_EMAIL, "Neha Lab");
        String pharmacyToken = seedStaffAndLogin(Role.PHARMACY_STAFF, PHARMACY_EMAIL, "Arjun Pharmacy");
        long ashaId = patientIdByEmail(PATIENT1_EMAIL);
        long rohanId = patientIdByEmail(PATIENT2_EMAIL);
        book(ashaToken, doctorId, mondaySchedule, TODAY, "09:40");
        book(rohanToken, doctorId, mondaySchedule, TODAY, "10:00");
        long labQueueId = seedServiceQueue(chain[1], ServiceType.LABORATORY,
                "Central Laboratory - Sample Collection", "LAB-1", 8);
        long pharmacyQueueId = seedServiceQueue(chain[1], ServiceType.PHARMACY,
                "Main Pharmacy Counter", "PHARM-1", 6);

        // Role matrix: anonymous 401, wrong role 403, cross-scope 403.
        mockMvc.perform(get("/api/lab/queue")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/lab/queue").header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/lab/queue").header(HttpHeaders.AUTHORIZATION, bearer(doctorToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/lab/queue").header(HttpHeaders.AUTHORIZATION, bearer(pharmacyToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/pharmacy/queue").header(HttpHeaders.AUTHORIZATION, bearer(labToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(authedPost("/api/lab/queue/" + labQueueId + "/call-next", pharmacyToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/doctor/service-orders")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/doctor/service-orders").header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/patients/me/service-tokens")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/patients/me/service-tokens").header(HttpHeaders.AUTHORIZATION, bearer(doctorToken)))
                .andExpect(status().isForbidden());

        // Empty queue error paths.
        mockMvc.perform(authedPost("/api/lab/queue/" + labQueueId + "/call-next", labToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("There are no patients waiting in this queue."));
        mockMvc.perform(authedPost("/api/lab/queue/" + labQueueId + "/recall", labToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("No patient is currently called. Call the next patient first."));
        mockMvc.perform(authedPost("/api/lab/queue/" + labQueueId + "/skip", labToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("No patient is currently called. Call the next patient first."));
        mockMvc.perform(authedPost("/api/lab/queue/" + labQueueId + "/start-service", labToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Call a patient before starting the service."));
        mockMvc.perform(authedPost("/api/lab/queue/" + labQueueId + "/complete-service", labToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("No service is currently in progress."));

        // A pharmacy queue id is invisible to laboratory staff and vice versa.
        mockMvc.perform(get("/api/lab/queue/{queueId}", pharmacyQueueId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(labToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Service queue not found."));
        mockMvc.perform(get("/api/lab/queue/{queueId}", 999999)
                        .header(HttpHeaders.AUTHORIZATION, bearer(labToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Service queue not found."));

        // Seed both queues independently: lab L-001 + L-002, pharmacy P-001.
        long labToken1 = createOrder(doctorToken, ashaId, "LABORATORY", "Complete Blood Count", null)
                .get("tokenId").asLong();
        long labToken2 = createOrder(doctorToken, rohanId, "LABORATORY", "Blood Sugar", null)
                .get("tokenId").asLong();
        createOrder(doctorToken, ashaId, "PHARMACY", "Paracetamol 650mg", null);

        mockMvc.perform(get("/api/pharmacy/queue").header(HttpHeaders.AUTHORIZATION, bearer(pharmacyToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.queues", hasSize(1)))
                .andExpect(jsonPath("$.queues[0].queueId").value(pharmacyQueueId))
                .andExpect(jsonPath("$.queues[0].serviceType").value("PHARMACY"))
                .andExpect(jsonPath("$.queues[0].waiting").value(1))
                .andExpect(jsonPath("$.queues[0].total").value(1));
        mockMvc.perform(get("/api/lab/queue/{queueId}", labQueueId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(labToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.waitingQueue", hasSize(2)))
                .andExpect(jsonPath("$.waitingQueue[0].tokenNumber").value("L-001"))
                .andExpect(jsonPath("$.waitingQueue[1].tokenNumber").value("L-002"));

        // Call next, then calling again conflicts.
        mockMvc.perform(authedPost("/api/lab/queue/" + labQueueId + "/call-next", labToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.called.tokenNumber").value("L-001"));
        mockMvc.perform(authedPost("/api/lab/queue/" + labQueueId + "/call-next", labToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("Token L-001 is already called. Start the service, recall or skip it first."));

        // Cancel a waiting token without a reason (default message) ...
        mockMvc.perform(postJson("/api/lab/queue/" + labQueueId + "/tokens/" + labToken2 + "/cancel",
                        labToken, Map.of()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.waitingQueue", hasSize(0)))
                .andExpect(jsonPath("$.called.tokenNumber").value("L-001"))
                .andExpect(jsonPath("$.recentlyClosed[0].tokenNumber").value("L-002"))
                .andExpect(jsonPath("$.recentlyClosed[0].status").value("CANCELLED"))
                .andExpect(jsonPath("$.recentlyClosed[0].closeReason").value("Cancelled at the counter"))
                .andExpect(jsonPath("$.snapshot.counts.cancelled").value(1));

        // ... and then cancel the called token with a custom reason. Both closures share the fixed
        // test clock instant, so the recently-closed list falls back to sequence order (L-002, L-001).
        mockMvc.perform(postJson("/api/lab/queue/" + labQueueId + "/tokens/" + labToken1 + "/cancel",
                        labToken, Map.of("reason", "  Patient left without informing  ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.called", nullValue()))
                .andExpect(jsonPath("$.canCallNext").value(false))
                .andExpect(jsonPath("$.recentlyClosed[0].tokenNumber").value("L-002"))
                .andExpect(jsonPath("$.recentlyClosed[0].closeReason").value("Cancelled at the counter"))
                .andExpect(jsonPath("$.recentlyClosed[1].tokenNumber").value("L-001"))
                .andExpect(jsonPath("$.recentlyClosed[1].status").value("CANCELLED"))
                .andExpect(jsonPath("$.recentlyClosed[1].closeReason").value("Patient left without informing"))
                .andExpect(jsonPath("$.snapshot.counts.cancelled").value(2));

        // Cancelling an already closed token conflicts; unknown token 404.
        mockMvc.perform(postJson("/api/lab/queue/" + labQueueId + "/tokens/" + labToken1 + "/cancel",
                        labToken, Map.of()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Only waiting or called tokens can be cancelled."));
        mockMvc.perform(postJson("/api/lab/queue/" + labQueueId + "/tokens/999999/cancel", labToken, Map.of()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Service token not found."));

        // Third lab order (L-003), called then skipped with default reason after oversized reason is rejected.
        long labToken3 = createOrder(doctorToken, ashaId, "LABORATORY", "Lipid Profile", null)
                .get("tokenId").asLong();
        mockMvc.perform(authedPost("/api/lab/queue/" + labQueueId + "/call-next", labToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.called.tokenNumber").value("L-003"))
                .andExpect(jsonPath("$.called.tokenId").value(labToken3));
        mockMvc.perform(postJson("/api/lab/queue/" + labQueueId + "/skip", labToken,
                        Map.of("reason", "x".repeat(250))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.reason").value("Reason must be at most 200 characters."));
        mockMvc.perform(postJson("/api/lab/queue/" + labQueueId + "/skip", labToken, Map.of()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recentlyClosed[0].tokenNumber").value("L-003"))
                .andExpect(jsonPath("$.recentlyClosed[0].status").value("SKIPPED"))
                .andExpect(jsonPath("$.recentlyClosed[0].closeReason")
                        .value("Patient did not respond when called"));

        // Pharmacy queue was never touched by lab actions.
        mockMvc.perform(get("/api/pharmacy/queue/{queueId}", pharmacyQueueId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(pharmacyToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.called", nullValue()))
                .andExpect(jsonPath("$.waitingQueue", hasSize(1)))
                .andExpect(jsonPath("$.waitingQueue[0].tokenNumber").value("P-001"))
                .andExpect(jsonPath("$.canCallNext").value(true));

        // Asha's patient view spans both service types with accurate labels.
        MvcResult ashaTokens = mockMvc.perform(get("/api/patients/me/service-tokens")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andReturn();
        JsonNode list = readBody(ashaTokens);
        JsonNode cancelled = findToken(list, "L-001");
        assertThat(cancelled).isNotNull();
        assertThat(cancelled.get("status").asText()).isEqualTo("CANCELLED");
        assertThat(cancelled.get("activeInQueue").asBoolean()).isFalse();
        assertThat(cancelled.get("positionLabel").asText()).isEqualTo("This token was cancelled.");
        JsonNode skipped = findToken(list, "L-003");
        assertThat(skipped).isNotNull();
        assertThat(skipped.get("status").asText()).isEqualTo("SKIPPED");
        assertThat(skipped.get("positionLabel").asText()).isEqualTo("This token was skipped.");
        JsonNode pharmacyWaiting = findToken(list, "P-001");
        assertThat(pharmacyWaiting).isNotNull();
        assertThat(pharmacyWaiting.get("status").asText()).isEqualTo("WAITING");
        assertThat(pharmacyWaiting.get("activeInQueue").asBoolean()).isTrue();
        assertThat(pharmacyWaiting.get("patientsAhead").asInt()).isZero();
        assertThat(pharmacyWaiting.get("positionLabel").asText()).isEqualTo("You are next in line.");
        assertThat(list.toString()).doesNotContain("Rohan", PATIENT2_EMAIL);

        // Audit + notifications captured for cancellations and skips.
        assertThat(auditActions()).contains("SERVICE_TOKEN_CANCELLED", "SERVICE_TOKEN_SKIPPED");
        assertThat(notificationTypesFor(PATIENT1_EMAIL)).contains(NotificationType.SERVICE_TOKEN_CANCELLED,
                NotificationType.SERVICE_TOKEN_SKIPPED, NotificationType.SERVICE_TOKEN_ISSUED);
        assertThat(notificationTypesFor(PATIENT2_EMAIL)).contains(NotificationType.SERVICE_TOKEN_ISSUED,
                NotificationType.SERVICE_TOKEN_CANCELLED);
    }

    @Test
    void publicKioskServiceQueues_areAnonymousAndPrivacySafe() throws Exception {
        long[] chain = createCareChain();
        long doctorId = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long mondaySchedule = createSchedule(doctorId, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String doctorToken = login(DOCTOR1_EMAIL, DOCTOR_PASSWORD);
        String labToken = seedStaffAndLogin(Role.LAB_STAFF, LAB_EMAIL, "Neha Lab");
        long ashaId = patientIdByEmail(PATIENT1_EMAIL);
        book(ashaToken, doctorId, mondaySchedule, TODAY, "09:40");
        long labQueueId = seedServiceQueue(chain[1], ServiceType.LABORATORY,
                "Central Laboratory - Sample Collection", "LAB-1", 8);
        long pharmacyQueueId = seedServiceQueue(chain[1], ServiceType.PHARMACY,
                "Main Pharmacy Counter", "PHARM-1", 6);
        createOrder(doctorToken, ashaId, "LABORATORY", "Complete Blood Count", null);
        createOrder(doctorToken, ashaId, "LABORATORY", "Lipid Profile", null);
        createOrder(doctorToken, ashaId, "PHARMACY", "Paracetamol 650mg", null);

        // Lab staff calls L-001 and starts the service.
        mockMvc.perform(authedPost("/api/lab/queue/" + labQueueId + "/call-next", labToken))
                .andExpect(status().isOk());
        mockMvc.perform(authedPost("/api/lab/queue/" + labQueueId + "/start-service", labToken))
                .andExpect(status().isOk());

        // Anonymous queue list covers both service types.
        MvcResult queuesResult = mockMvc.perform(get("/api/kiosk/service-queue/queues"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].queueId").value(labQueueId))
                .andExpect(jsonPath("$[0].serviceType").value("LABORATORY"))
                .andExpect(jsonPath("$[0].queueName").value("Central Laboratory - Sample Collection"))
                .andExpect(jsonPath("$[1].queueId").value(pharmacyQueueId))
                .andExpect(jsonPath("$[1].serviceType").value("PHARMACY"))
                .andReturn();
        assertThat(readBody(queuesResult).toString())
                .doesNotContain("Asha", "Rao", PATIENT1_EMAIL, "patientName", "patientPhone", "patientId");

        // Anonymous snapshot for today: L-001 in service, L-002 waiting.
        MvcResult snapshotResult = mockMvc.perform(get("/api/kiosk/service-queue/{queueId}", labQueueId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("SERVICE_QUEUE_UPDATED"))
                .andExpect(jsonPath("$.queueId").value(labQueueId))
                .andExpect(jsonPath("$.queueName").value("Central Laboratory - Sample Collection"))
                .andExpect(jsonPath("$.queueCode").value("LAB-1"))
                .andExpect(jsonPath("$.serviceType").value("LABORATORY"))
                .andExpect(jsonPath("$.branchName").value("Main Branch"))
                .andExpect(jsonPath("$.hospitalName").value("Sunrise Hospital"))
                .andExpect(jsonPath("$.tokenDate").value("2026-12-21"))
                .andExpect(jsonPath("$.inService.tokenNumber").value("L-001"))
                .andExpect(jsonPath("$.inService.called").value(false))
                .andExpect(jsonPath("$.called", nullValue()))
                .andExpect(jsonPath("$.queue", hasSize(1)))
                .andExpect(jsonPath("$.queue[0].tokenNumber").value("L-002"))
                .andExpect(jsonPath("$.queue[0].called").value(false))
                .andExpect(jsonPath("$.counts.waiting").value(1))
                .andExpect(jsonPath("$.counts.called").value(0))
                .andExpect(jsonPath("$.counts.inService").value(1))
                .andExpect(jsonPath("$.counts.total").value(2))
                .andReturn();
        assertThat(readBody(snapshotResult).toString())
                .doesNotContain("Asha", "Rao", PATIENT1_EMAIL, "patientName", "patientPhone", "patientId");

        // Pharmacy snapshot is independent and has its own waiting token.
        mockMvc.perform(get("/api/kiosk/service-queue/{queueId}", pharmacyQueueId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceType").value("PHARMACY"))
                .andExpect(jsonPath("$.inService", nullValue()))
                .andExpect(jsonPath("$.called", nullValue()))
                .andExpect(jsonPath("$.queue", hasSize(1)))
                .andExpect(jsonPath("$.queue[0].tokenNumber").value("P-001"))
                .andExpect(jsonPath("$.counts.waiting").value(1))
                .andExpect(jsonPath("$.counts.total").value(1));

        // Another day is empty; unknown queue is 404.
        mockMvc.perform(get("/api/kiosk/service-queue/{queueId}", labQueueId).param("date", "2026-12-22"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenDate").value("2026-12-22"))
                .andExpect(jsonPath("$.inService", nullValue()))
                .andExpect(jsonPath("$.queue", hasSize(0)))
                .andExpect(jsonPath("$.counts.total").value(0));
        mockMvc.perform(get("/api/kiosk/service-queue/{queueId}", 999999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Service queue not found."));
    }
}
