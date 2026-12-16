package com.mediqueue.mediqueue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
import com.mediqueue.mediqueue.entity.Role;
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
import com.mediqueue.mediqueue.repository.UserRepository;
import com.mediqueue.mediqueue.security.TokenDenylistService;
import com.mediqueue.mediqueue.service.NotificationService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificationIntegrationTest {

    private static final String DOCTOR_PASSWORD = "Doctor123";
    private static final String DOCTOR1_EMAIL = "dr.vikram.mehta@mediqueue.test";
    private static final String PATIENT1_EMAIL = "asha.rao@example.com";
    private static final String PATIENT2_EMAIL = "rohan.shah@example.com";
    private static final String RECEPTION_EMAIL = "ravi.reception@mediqueue.test";
    private static final String RECEPTION_PASSWORD = "StaffPass123";
    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    // Monday 21 Dec 2026, 09:30 IST - the fixed "today" used by the service clock.
    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-21T04:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 21);
    private static final LocalDate TOMORROW = LocalDate.of(2026, 12, 22);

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
    private NotificationService notificationService;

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

    private String seedReceptionistAndLogin() throws Exception {
        User receptionist = new User();
        receptionist.setEmail(RECEPTION_EMAIL);
        receptionist.setFullName("Ravi Reception");
        receptionist.setRole(Role.RECEPTIONIST);
        receptionist.setEnabled(true);
        receptionist.setPasswordHash(passwordEncoder.encode(RECEPTION_PASSWORD));
        userRepository.saveAndFlush(receptionist);
        return login(RECEPTION_EMAIL, RECEPTION_PASSWORD);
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
        body.put("reason", "Notification test visit");
        MvcResult result = mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isCreated())
                .andReturn();
        return readBody(result);
    }

    private long patientTokenId(String patientToken) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/patients/me/tokens")
                        .param("scope", "all")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andReturn();
        return readBody(result).get("content").get(0).get("id").asLong();
    }

    private JsonNode patientTokenDetail(String patientToken, long tokenId) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/patients/me/tokens/{id}", tokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andReturn();
        return readBody(result);
    }

    private long lookupPatientId(String receptionToken, String query) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/reception/patients")
                        .param("query", query)
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andReturn();
        return readBody(result).get("content").get(0).get("patientId").asLong();
    }

    private void manualCheckIn(String receptionToken, long tokenId) throws Exception {
        mockMvc.perform(patch("/api/reception/tokens/{id}/check-in", tokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk());
    }

    private MockHttpServletRequestBuilder doctorPost(String url, String doctorToken) {
        return post(url).header(HttpHeaders.AUTHORIZATION, bearer(doctorToken));
    }

    private JsonNode notificationPage(String token, String filter) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/notifications")
                        .param("filter", filter)
                        .param("size", "50")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andReturn();
        return readBody(result);
    }

    private List<String> notificationTypes(String token) throws Exception {
        JsonNode content = notificationPage(token, "all").get("content");
        return java.util.stream.StreamSupport.stream(content.spliterator(), false)
                .map(node -> node.get("type").asText())
                .toList();
    }

    private JsonNode firstNotification(String token, String filter) throws Exception {
        JsonNode content = notificationPage(token, filter).get("content");
        assertThat(content.size()).isGreaterThan(0);
        return content.get(0);
    }

    private long unreadCount(String token) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/notifications/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andReturn();
        return readBody(result).get("unread").asLong();
    }

    // ---- tests ----

    @Test
    void notificationInbox_isPersistedScopedPerUserAndTracksReads() throws Exception {
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String rohanToken = registerPatient("Rohan Shah", PATIENT2_EMAIL);

        // Registration produces a persisted welcome notification for the new patient only.
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].type").value("WELCOME"))
                .andExpect(jsonPath("$.content[0].category").value("ACCOUNT"))
                .andExpect(jsonPath("$.content[0].title").value("Welcome to MediQueue"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Hi Asha Rao, your patient account is ready. You can book appointments, receive "
                                + "digital tokens and follow your live queue from this portal."))
                .andExpect(jsonPath("$.content[0].link").value("/patient"))
                .andExpect(jsonPath("$.content[0].entityType").value("USER"))
                .andExpect(jsonPath("$.content[0].read").value(false))
                .andExpect(jsonPath("$.content[0].readAt", nullValue()))
                .andExpect(jsonPath("$.content[0].createdAt", notNullValue()));

        long ashaNotificationId = firstNotification(ashaToken, "all").get("id").asLong();
        assertThat(unreadCount(ashaToken)).isEqualTo(1);
        assertThat(unreadCount(rohanToken)).isEqualTo(1);

        mockMvc.perform(get("/api/notifications").param("filter", "unread")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/notifications").param("filter", "archive")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Unknown filter. Use all or unread."));

        // Another patient cannot read or mark Asha's notification.
        mockMvc.perform(patch("/api/notifications/{id}/read", ashaNotificationId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Notification not found."));
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].type").value("WELCOME"))
                .andExpect(jsonPath("$.content[0].message", containsString("Hi Rohan Shah")))
                .andExpect(jsonPath("$.content[0].read").value(false));
        mockMvc.perform(patch("/api/notifications/{id}/read", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Notification not found."));

        // Mark one as read: idempotent, audited once, unread count drops.
        mockMvc.perform(patch("/api/notifications/{id}/read", ashaNotificationId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ashaNotificationId))
                .andExpect(jsonPath("$.type").value("WELCOME"))
                .andExpect(jsonPath("$.read").value(true))
                .andExpect(jsonPath("$.readAt", notNullValue()));
        mockMvc.perform(patch("/api/notifications/{id}/read", ashaNotificationId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        assertThat(unreadCount(ashaToken)).isZero();
        mockMvc.perform(get("/api/notifications").param("filter", "unread")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content", hasSize(0)));
        mockMvc.perform(get("/api/notifications").param("filter", "all")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].read").value(true));

        long readAudits = auditLogRepository.findAll().stream()
                .filter(log -> "NOTIFICATION_READ".equals(log.getAction())
                        && String.valueOf(ashaNotificationId).equals(log.getEntityId()))
                .count();
        assertThat(readAudits).isEqualTo(1);

        // Mark all as read for Rohan.
        mockMvc.perform(post("/api/notifications/read-all")
                        .header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated").value(1))
                .andExpect(jsonPath("$.unread").value(0));
        mockMvc.perform(post("/api/notifications/read-all")
                        .header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated").value(0))
                .andExpect(jsonPath("$.unread").value(0));

        User rohan = userRepository.findByEmailIgnoreCase(PATIENT2_EMAIL).orElseThrow();
        List<AuditLog> readAllAudits = auditLogRepository.findAll().stream()
                .filter(log -> "NOTIFICATIONS_READ_ALL".equals(log.getAction())
                        && String.valueOf(rohan.getId()).equals(log.getEntityId()))
                .toList();
        assertThat(readAllAudits).hasSize(1);
        assertThat(readAllAudits.get(0).getDetails()).contains("\"updated\":1");
        assertThat(readAllAudits.get(0).getEntityType()).isEqualTo("USER");
    }

    @Test
    void bookingRescheduleAndCancellation_notifyPatientDoctorAndReception() throws Exception {
        long[] chain = createCareChain();
        long doctorId = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long scheduleId = createSchedule(doctorId, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String doctorToken = login(DOCTOR1_EMAIL, DOCTOR_PASSWORD);
        String receptionToken = seedReceptionistAndLogin();

        // Booking confirms to the patient (with the issued token) and alerts the doctor.
        JsonNode appointment = book(ashaToken, doctorId, scheduleId, TODAY, "09:40");
        long appointmentId = appointment.get("id").asLong();

        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].type").value("APPOINTMENT_BOOKED"))
                .andExpect(jsonPath("$.content[0].category").value("APPOINTMENT"))
                .andExpect(jsonPath("$.content[0].title").value("Appointment confirmed"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Your appointment with Dr. Vikram Mehta (Cardiology) on Mon 21 Dec 2026 at 09:40 is "
                                + "confirmed. Token T-001 has been issued — open My Tokens to view the QR pass."))
                .andExpect(jsonPath("$.content[0].link").value("/patient/appointments"))
                .andExpect(jsonPath("$.content[0].entityType").value("APPOINTMENT"))
                .andExpect(jsonPath("$.content[0].entityId").value(String.valueOf(appointmentId)))
                .andExpect(jsonPath("$.content[0].read").value(false));
        assertThat(unreadCount(ashaToken)).isEqualTo(2);

        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(doctorToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].type").value("APPOINTMENT_BOOKED"))
                .andExpect(jsonPath("$.content[0].title").value("New appointment booked"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Asha Rao booked Mon 21 Dec 2026 at 09:40 with you (Cardiology). Token T-001 issued."))
                .andExpect(jsonPath("$.content[0].link").value("/doctor/appointments"))
                .andExpect(jsonPath("$.content[0].entityId").value(String.valueOf(appointmentId)));
        assertThat(unreadCount(receptionToken)).isZero();

        // Rescheduling moves the visit, issues a new token and notifies the patient and the doctor.
        mockMvc.perform(patch("/api/patients/me/appointments/{id}/reschedule", appointmentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("scheduleId", scheduleId, "appointmentDate", TODAY.toString(),
                                "startTime", "10:00"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].type").value("APPOINTMENT_RESCHEDULED"))
                .andExpect(jsonPath("$.content[0].title").value("Appointment rescheduled"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Your appointment has been moved to Mon 21 Dec 2026 at 10:00 with Dr. Vikram Mehta "
                                + "(Cardiology, Main Branch). New token T-002 has been issued and the previous "
                                + "token is cancelled."))
                .andExpect(jsonPath("$.content[0].link").value("/patient/appointments"));

        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(doctorToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].type").value("APPOINTMENT_RESCHEDULED"))
                .andExpect(jsonPath("$.content[0].title").value("Appointment rescheduled"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Asha Rao's appointment has been moved to Mon 21 Dec 2026 at 10:00 with you. "
                                + "New token T-002 issued."))
                .andExpect(jsonPath("$.content[0].link").value("/doctor/appointments"));

        // A patient cancellation notifies the patient, the doctor and enabled receptionists.
        mockMvc.perform(patch("/api/patients/me/appointments/{id}/cancel", appointmentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("reason", "Fever"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].type").value("APPOINTMENT_CANCELLED"))
                .andExpect(jsonPath("$.content[0].title").value("Appointment cancelled"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Your appointment with Dr. Vikram Mehta on Mon 21 Dec 2026 at 10:00 was cancelled. "
                                + "Reason: Fever. Any active token for this visit is no longer valid."));

        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(doctorToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].type").value("APPOINTMENT_CANCELLED"))
                .andExpect(jsonPath("$.content[0].title").value("Appointment cancelled"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Asha Rao's appointment on Mon 21 Dec 2026 at 10:00 was cancelled by the patient. "
                                + "Reason: Fever."));

        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].type").value("APPOINTMENT_CANCELLED"))
                .andExpect(jsonPath("$.content[0].category").value("APPOINTMENT"))
                .andExpect(jsonPath("$.content[0].title").value("Appointment slot released"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Asha Rao cancelled their appointment with Dr. Vikram Mehta on Mon 21 Dec 2026 at "
                                + "10:00. The slot is now available for booking."))
                .andExpect(jsonPath("$.content[0].link").value("/reception/appointments"))
                .andExpect(jsonPath("$.content[0].entityId").value(String.valueOf(appointmentId)))
                .andExpect(jsonPath("$.content[0].read").value(false));
    }

    @Test
    void receptionStatusUpdatesAndCancellation_notifyPatientOnly() throws Exception {
        long[] chain = createCareChain();
        long doctorId = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long scheduleId = createSchedule(doctorId, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String rohanToken = registerPatient("Rohan Shah", PATIENT2_EMAIL);
        String doctorToken = login(DOCTOR1_EMAIL, DOCTOR_PASSWORD);
        String receptionToken = seedReceptionistAndLogin();

        long completedId = book(ashaToken, doctorId, scheduleId, TODAY, "09:40").get("id").asLong();
        long noShowId = book(rohanToken, doctorId, scheduleId, TODAY, "10:00").get("id").asLong();
        long cancelledId = book(ashaToken, doctorId, scheduleId, TODAY, "10:20").get("id").asLong();

        mockMvc.perform(patch("/api/reception/appointments/{id}/status", completedId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "COMPLETED"))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].type").value("APPOINTMENT_COMPLETED"))
                .andExpect(jsonPath("$.content[0].title").value("Visit completed"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Your appointment with Dr. Vikram Mehta on Mon 21 Dec 2026 at 09:40 is marked "
                                + "completed. Thank you for visiting Sunrise Hospital."))
                .andExpect(jsonPath("$.content[0].entityId").value(String.valueOf(completedId)));

        mockMvc.perform(patch("/api/reception/appointments/{id}/status", noShowId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "NO_SHOW"))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].type").value("APPOINTMENT_NO_SHOW"))
                .andExpect(jsonPath("$.content[0].title").value("Appointment marked no-show"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Your appointment with Dr. Vikram Mehta on Mon 21 Dec 2026 at 10:00 was marked as a "
                                + "no-show. Please contact the hospital reception if you think this is a mistake."))
                .andExpect(jsonPath("$.content[0].entityId").value(String.valueOf(noShowId)));

        // Cancelling on behalf of the patient does not alert the doctor or other receptionists.
        mockMvc.perform(patch("/api/reception/appointments/{id}/cancel", cancelledId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("reason", "Doctor emergency"))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.content[0].type").value("APPOINTMENT_CANCELLED"))
                .andExpect(jsonPath("$.content[0].title").value("Appointment cancelled"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Your appointment with Dr. Vikram Mehta on Mon 21 Dec 2026 at 10:20 was cancelled. "
                                + "Reason: Doctor emergency. Any active token for this visit is no longer valid."))
                .andExpect(jsonPath("$.content[0].entityId").value(String.valueOf(cancelledId)))
                .andExpect(jsonPath("$.content[1].type").value("APPOINTMENT_COMPLETED"));

        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(doctorToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].type").value("APPOINTMENT_CANCELLED"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Asha Rao's appointment on Mon 21 Dec 2026 at 10:20 was cancelled. "
                                + "Reason: Doctor emergency."));
        assertThat(unreadCount(receptionToken)).isZero();
    }

    @Test
    void kioskCheckInAndQueueLifecycle_notifyPatientsAndReception() throws Exception {
        long[] chain = createCareChain();
        long doctorId = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long scheduleId = createSchedule(doctorId, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String rohanToken = registerPatient("Rohan Shah", PATIENT2_EMAIL);
        String doctorToken = login(DOCTOR1_EMAIL, DOCTOR_PASSWORD);
        String receptionToken = seedReceptionistAndLogin();

        book(ashaToken, doctorId, scheduleId, TODAY, "09:40");
        book(rohanToken, doctorId, scheduleId, TODAY, "10:00");
        long ashaTokenId = patientTokenId(ashaToken);
        long rohanTokenId = patientTokenId(rohanToken);
        String ashaQr = patientTokenDetail(ashaToken, ashaTokenId).get("qrPayload").asText();

        // Kiosk check-in (anonymous) notifies the patient and enabled receptionists.
        mockMvc.perform(post("/api/kiosk/check-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("qrPayload", ashaQr))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].type").value("TOKEN_CHECKED_IN"))
                .andExpect(jsonPath("$.content[0].category").value("TOKEN"))
                .andExpect(jsonPath("$.content[0].title").value("Checked in — T-001"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Token T-001 for Dr. Vikram Mehta (Cardiology) is checked in at the self-service kiosk. "
                                + "Please wait in the waiting area until your token is called."))
                .andExpect(jsonPath("$.content[0].link").value("/patient/tokens"))
                .andExpect(jsonPath("$.content[0].entityType").value("QUEUE_TOKEN"))
                .andExpect(jsonPath("$.content[0].entityId").value(String.valueOf(ashaTokenId)))
                .andExpect(jsonPath("$.content[1].type").value("QUEUE_NEAR_TURN"))
                .andExpect(jsonPath("$.content[1].category").value("QUEUE"))
                .andExpect(jsonPath("$.content[1].title").value("You are next in line"))
                .andExpect(jsonPath("$.content[1].message").value(
                        "You are next for Dr. Vikram Mehta (Cardiology). Token T-001 — please stay near the "
                                + "consultation room."))
                .andExpect(jsonPath("$.content[2].type").value("APPOINTMENT_BOOKED"))
                .andExpect(jsonPath("$.content[3].type").value("WELCOME"));

        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].type").value("KIOSK_CHECK_IN"))
                .andExpect(jsonPath("$.content[0].category").value("TOKEN"))
                .andExpect(jsonPath("$.content[0].title").value("Kiosk check-in"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Asha Rao checked in at the kiosk with token T-001 for Dr. Vikram Mehta on "
                                + "Mon 21 Dec 2026."))
                .andExpect(jsonPath("$.content[0].link").value("/reception/queue"))
                .andExpect(jsonPath("$.content[0].entityType").value("QUEUE_TOKEN"))
                .andExpect(jsonPath("$.content[0].entityId").value(String.valueOf(ashaTokenId)));

        // Manual reception check-in notifies only the patient; Rohan is second in line.
        manualCheckIn(receptionToken, rohanTokenId);
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].type").value("TOKEN_CHECKED_IN"))
                .andExpect(jsonPath("$.content[0].title").value("Checked in — T-002"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Token T-002 for Dr. Vikram Mehta (Cardiology) is checked in by reception. Please wait "
                                + "in the waiting area until your token is called."))
                .andExpect(jsonPath("$.content[1].type").value("APPOINTMENT_BOOKED"))
                .andExpect(jsonPath("$.content[2].type").value("WELCOME"));
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        // Call next: Asha is called, Rohan becomes first in line and receives one "near turn" alert.
        mockMvc.perform(doctorPost("/api/doctor/queue/call-next", doctorToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.content[0].type").value("TOKEN_CALLED"))
                .andExpect(jsonPath("$.content[0].title").value("Your token has been called — T-001"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Token T-001 is being called now for Dr. Vikram Mehta (Cardiology). Please proceed to "
                                + "the doctor's room."))
                .andExpect(jsonPath("$.content[0].entityId").value(String.valueOf(ashaTokenId)));
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].type").value("QUEUE_NEAR_TURN"))
                .andExpect(jsonPath("$.content[0].title").value("You are next in line"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "You are next for Dr. Vikram Mehta (Cardiology). Token T-002 — please stay near the "
                                + "consultation room."))
                .andExpect(jsonPath("$.content[0].entityId").value(String.valueOf(rohanTokenId)));

        // Recall increments the call count in the patient notification.
        mockMvc.perform(doctorPost("/api/doctor/queue/recall", doctorToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(6))
                .andExpect(jsonPath("$.content[0].type").value("TOKEN_RECALLED"))
                .andExpect(jsonPath("$.content[0].title").value("Token recalled — T-001"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Your token T-001 is being recalled (call #2) for Dr. Vikram Mehta (Cardiology). "
                                + "Please proceed to the doctor's room right away."));

        // Skipping alerts Asha; the "near turn" alert for Rohan is not duplicated.
        mockMvc.perform(doctorPost("/api/doctor/queue/skip", doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("reason", "Patient not present"))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(7))
                .andExpect(jsonPath("$.content[0].type").value("TOKEN_SKIPPED"))
                .andExpect(jsonPath("$.content[0].title").value("Token skipped — T-001"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Token T-001 for Dr. Vikram Mehta was skipped: Patient not present. Please contact the "
                                + "reception desk if you are still waiting."));
        assertThat(notificationTypes(rohanToken).stream().filter("QUEUE_NEAR_TURN"::equals).count()).isEqualTo(1);

        // Call, start and complete Rohan's consultation.
        mockMvc.perform(doctorPost("/api/doctor/queue/call-next", doctorToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.content[0].type").value("TOKEN_CALLED"))
                .andExpect(jsonPath("$.content[0].title").value("Your token has been called — T-002"))
                .andExpect(jsonPath("$.content[0].entityId").value(String.valueOf(rohanTokenId)));

        mockMvc.perform(doctorPost("/api/doctor/queue/start-consultation", doctorToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(6))
                .andExpect(jsonPath("$.content[0].type").value("CONSULTATION_STARTED"))
                .andExpect(jsonPath("$.content[0].category").value("CONSULTATION"))
                .andExpect(jsonPath("$.content[0].title").value("Consultation started"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Your consultation with Dr. Vikram Mehta has started for token T-002."));

        mockMvc.perform(doctorPost("/api/doctor/queue/complete-consultation", doctorToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(7))
                .andExpect(jsonPath("$.content[0].type").value("CONSULTATION_COMPLETED"))
                .andExpect(jsonPath("$.content[0].title").value("Consultation completed"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Your consultation with Dr. Vikram Mehta (token T-002) is complete. Please follow the "
                                + "doctor's advice and collect any prescriptions or reports from the hospital "
                                + "counters."))
                .andExpect(jsonPath("$.content[1].type").value("CONSULTATION_STARTED"));

        // The doctor only received the two booking notifications; reception only the kiosk alert.
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(doctorToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].type").value("APPOINTMENT_BOOKED"))
                .andExpect(jsonPath("$.content[1].type").value("APPOINTMENT_BOOKED"));
        assertThat(unreadCount(receptionToken)).isEqualTo(1);
    }

    @Test
    void walkInToken_notifiesPatientButNotReceptionOrDoctor() throws Exception {
        long[] chain = createCareChain();
        long doctorId = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        createSchedule(doctorId, 1, "09:00", "12:00", 20, 6);
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String doctorToken = login(DOCTOR1_EMAIL, DOCTOR_PASSWORD);
        String receptionToken = seedReceptionistAndLogin();
        long ashaPatientId = lookupPatientId(receptionToken, "Asha");

        MvcResult result = mockMvc.perform(post("/api/reception/tokens/walk-in")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("patientId", ashaPatientId, "doctorId", doctorId))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token.tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.token.status").value("CHECKED_IN"))
                .andReturn();
        long tokenId = readBody(result).get("token").get("id").asLong();

        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].type").value("TOKEN_ISSUED"))
                .andExpect(jsonPath("$.content[0].category").value("TOKEN"))
                .andExpect(jsonPath("$.content[0].title").value("Walk-in token issued — T-001"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Walk-in token T-001 for Dr. Vikram Mehta (Cardiology) was issued on Mon 21 Dec 2026 and "
                                + "you are checked in. Please wait until your token is called."))
                .andExpect(jsonPath("$.content[0].link").value("/patient/tokens"))
                .andExpect(jsonPath("$.content[0].entityType").value("QUEUE_TOKEN"))
                .andExpect(jsonPath("$.content[0].entityId").value(String.valueOf(tokenId)))
                .andExpect(jsonPath("$.content[0].read").value(false))
                .andExpect(jsonPath("$.content[1].type").value("QUEUE_NEAR_TURN"))
                .andExpect(jsonPath("$.content[1].title").value("You are next in line"))
                .andExpect(jsonPath("$.content[2].type").value("WELCOME"));

        assertThat(unreadCount(receptionToken)).isZero();
        assertThat(unreadCount(doctorToken)).isZero();
    }

    @Test
    void appointmentReminderJob_createsOneReminderPerTomorrowsBookedVisit() throws Exception {
        long[] chain = createCareChain();
        long doctorId = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long mondaySchedule = createSchedule(doctorId, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        long tuesdaySchedule = createSchedule(doctorId, 2, "09:00", "12:00", 20, 6).get("id").asLong();
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String rohanToken = registerPatient("Rohan Shah", PATIENT2_EMAIL);
        String doctorToken = login(DOCTOR1_EMAIL, DOCTOR_PASSWORD);

        book(ashaToken, doctorId, mondaySchedule, TODAY, "09:40");
        long ashaTomorrowAppointmentId = book(ashaToken, doctorId, tuesdaySchedule, TOMORROW, "09:00").get("id").asLong();
        long rohanTomorrowAppointmentId = book(rohanToken, doctorId, tuesdaySchedule, TOMORROW, "09:20").get("id").asLong();
        assertThat(ashaTomorrowAppointmentId).isNotEqualTo(rohanTomorrowAppointmentId);

        // First run: one reminder for each booked appointment tomorrow, none for today's visit.
        assertThat(notificationService.sendAppointmentReminders()).isEqualTo(2);

        mockMvc.perform(get("/api/notifications").param("filter", "unread")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].type").value("APPOINTMENT_REMINDER"))
                .andExpect(jsonPath("$.content[0].category").value("APPOINTMENT"))
                .andExpect(jsonPath("$.content[0].title").value("Appointment reminder"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Reminder: your appointment with Dr. Vikram Mehta (Cardiology, Main Branch) is tomorrow, "
                                + "Tue 22 Dec 2026 at 09:00. Please carry your token QR pass and check in on time."))
                .andExpect(jsonPath("$.content[0].link").value("/patient/appointments"))
                .andExpect(jsonPath("$.content[0].entityType").value("APPOINTMENT"))
                .andExpect(jsonPath("$.content[0].entityId").value(String.valueOf(ashaTomorrowAppointmentId)));
        assertThat(notificationTypes(ashaToken).stream().filter("APPOINTMENT_REMINDER"::equals).count()).isEqualTo(1);

        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].type").value("APPOINTMENT_REMINDER"))
                .andExpect(jsonPath("$.content[0].message").value(
                        "Reminder: your appointment with Dr. Vikram Mehta (Cardiology, Main Branch) is tomorrow, "
                                + "Tue 22 Dec 2026 at 09:20. Please carry your token QR pass and check in on time."))
                .andExpect(jsonPath("$.content[0].entityId").value(String.valueOf(rohanTomorrowAppointmentId)));

        // Repeated runs are no-ops thanks to the per-appointment/date dedupe key.
        assertThat(notificationService.sendAppointmentReminders()).isZero();
        assertThat(notificationTypes(ashaToken)).hasSize(4);
        assertThat(notificationTypes(rohanToken)).hasSize(3);

        // Doctors do not receive patient reminder rows.
        assertThat(notificationTypes(doctorToken)).containsOnly("APPOINTMENT_BOOKED", "APPOINTMENT_BOOKED",
                "APPOINTMENT_BOOKED");
    }

    @Test
    void notificationEndpoints_requireAuthenticationAndAreAvailableToEveryRole() throws Exception {
        long[] chain = createCareChain();
        createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL);
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String rohanToken = registerPatient("Rohan Shah", PATIENT2_EMAIL);
        String doctorToken = login(DOCTOR1_EMAIL, DOCTOR_PASSWORD);
        String receptionToken = seedReceptionistAndLogin();
        long ashaNotificationId = firstNotification(ashaToken, "all").get("id").asLong();

        // Anonymous callers are rejected on every notification endpoint.
        mockMvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/notifications/unread-count")).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/notifications/{id}/read", ashaNotificationId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/notifications/read-all")).andExpect(status().isUnauthorized());

        // Every authenticated role can open its own notification centre.
        for (String token : List.of(ashaToken, doctorToken, receptionToken, adminToken)) {
            mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/notifications/unread-count")
                            .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.unread", notNullValue()));
        }

        // Empty inbox for the doctor, receptionist and admin (they received nothing yet).
        for (String token : List.of(doctorToken, receptionToken, adminToken)) {
            mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(0))
                    .andExpect(jsonPath("$.content", hasSize(0)));
        }

        // Another role cannot mark Asha's notification as read.
        mockMvc.perform(patch("/api/notifications/{id}/read", ashaNotificationId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Notification not found."));
        mockMvc.perform(post("/api/notifications/read-all")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated").value(0))
                .andExpect(jsonPath("$.unread").value(0));
        assertThat(unreadCount(ashaToken)).isEqualTo(1);
        assertThat(unreadCount(rohanToken)).isEqualTo(1);
    }
}
