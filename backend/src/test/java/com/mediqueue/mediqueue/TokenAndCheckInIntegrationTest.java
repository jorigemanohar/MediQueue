package com.mediqueue.mediqueue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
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
import com.mediqueue.mediqueue.entity.Role;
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
import com.mediqueue.mediqueue.repository.PatientRepository;
import com.mediqueue.mediqueue.repository.QueueEventRepository;
import com.mediqueue.mediqueue.repository.QueueTokenRepository;
import com.mediqueue.mediqueue.repository.UserRepository;
import com.mediqueue.mediqueue.security.TokenDenylistService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TokenAndCheckInIntegrationTest {

    private static final String DOCTOR_PASSWORD = "Doctor123";
    private static final String DOCTOR1_EMAIL = "dr.vikram.mehta@mediqueue.test";
    private static final String DOCTOR2_EMAIL = "dr.test2@mediqueue.test";
    private static final String DOCTOR3_EMAIL = "dr.test3@mediqueue.test";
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
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private TokenDenylistService tokenDenylistService;

    @MockitoBean
    private Clock clock;

    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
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
        // Tokens reference patients, doctors and users with restrictive foreign keys, so
        // later integration test classes that truncate those tables must not see leftovers.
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
        body.put("reason", "Token test visit");
        MvcResult result = mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isCreated())
                .andReturn();
        return readBody(result);
    }

    private JsonNode listPatientTokens(String patientToken, String scope) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/patients/me/tokens")
                        .param("scope", scope)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andReturn();
        return readBody(result);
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

    private MockHttpServletRequestBuilder postJson(String url, String token, Object body) throws Exception {
        MockHttpServletRequestBuilder builder = post(url).contentType(MediaType.APPLICATION_JSON)
                .content(json(body));
        if (token != null) {
            builder.header(HttpHeaders.AUTHORIZATION, bearer(token));
        }
        return builder;
    }

    private MockHttpServletRequestBuilder patchJson(String url, String token, Object body) throws Exception {
        MockHttpServletRequestBuilder builder = patch(url).contentType(MediaType.APPLICATION_JSON)
                .content(json(body));
        if (token != null) {
            builder.header(HttpHeaders.AUTHORIZATION, bearer(token));
        }
        return builder;
    }

    // ---- tests ----

    @Test
    void bookingAutoIssuesDigitalTokenVisibleToPatientAndReception() throws Exception {
        long[] chain = createCareChain();
        JsonNode doctor = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL);
        long doctorId = doctor.get("id").asLong();
        long mondaySchedule = createSchedule(doctorId, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String rohanToken = registerPatient("Rohan Shah", PATIENT2_EMAIL);
        String receptionToken = seedReceptionistAndLogin();

        JsonNode ashaAppointment = book(ashaToken, doctorId, mondaySchedule, TODAY, "09:40");
        long ashaAppointmentId = ashaAppointment.get("id").asLong();
        book(rohanToken, doctorId, mondaySchedule, TODAY, "10:00");

        // Asha's booking automatically issued her the first token of the day for Dr. Mehta.
        mockMvc.perform(get("/api/patients/me/tokens").param("scope", "upcoming")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.content[0].sequenceNumber").value(1))
                .andExpect(jsonPath("$.content[0].tokenDate").value("2026-12-21"))
                .andExpect(jsonPath("$.content[0].source").value("APPOINTMENT"))
                .andExpect(jsonPath("$.content[0].status").value("WAITING"))
                .andExpect(jsonPath("$.content[0].appointmentId").value(ashaAppointmentId))
                .andExpect(jsonPath("$.content[0].appointmentDate").value("2026-12-21"))
                .andExpect(jsonPath("$.content[0].appointmentStartTime", startsWith("09:40")))
                .andExpect(jsonPath("$.content[0].appointmentEndTime", startsWith("10:00")))
                .andExpect(jsonPath("$.content[0].patientId").value(notNullValue()))
                .andExpect(jsonPath("$.content[0].patientName").value("Asha Rao"))
                .andExpect(jsonPath("$.content[0].doctorId").value(doctorId))
                .andExpect(jsonPath("$.content[0].doctorName").value("Dr. Vikram Mehta"))
                .andExpect(jsonPath("$.content[0].doctorSpecialization").value("Cardiology"))
                .andExpect(jsonPath("$.content[0].departmentName").value("Cardiology"))
                .andExpect(jsonPath("$.content[0].branchName").value("Main Branch"))
                .andExpect(jsonPath("$.content[0].hospitalName").value("Sunrise Hospital"))
                .andExpect(jsonPath("$.content[0].checkedInAt", nullValue()))
                .andExpect(jsonPath("$.content[0].closedAt", nullValue()));

        JsonNode upcoming = listPatientTokens(ashaToken, "upcoming");
        long ashaTokenId = upcoming.get("content").get(0).get("id").asLong();

        // Scope filters and validation.
        mockMvc.perform(get("/api/patients/me/tokens").param("scope", "past")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
        mockMvc.perform(get("/api/patients/me/tokens").param("scope", "all")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/patients/me/tokens").param("scope", "tomorrow")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Unknown scope. Use upcoming, past or all."));

        // Detail exposes a signed QR payload and PNG data URL for a waiting token.
        mockMvc.perform(get("/api/patients/me/tokens/{id}", ashaTokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token.tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.qrPayload", startsWith("MQ1." + ashaTokenId + ".")))
                .andExpect(jsonPath("$.qrImageDataUrl", startsWith("data:image/png;base64,")))
                .andExpect(jsonPath("$.checkIn", nullValue()));

        // The second booking that day received the next daily token number.
        mockMvc.perform(get("/api/patients/me/tokens").param("scope", "all")
                        .header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].tokenNumber").value("T-002"))
                .andExpect(jsonPath("$.content[0].patientName").value("Rohan Shah"));

        // Another patient cannot open Asha's token.
        mockMvc.perform(get("/api/patients/me/tokens/{id}", ashaTokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Token not found."));

        // Reception sees both tokens for the day with filters and token detail.
        mockMvc.perform(get("/api/reception/tokens").param("date", "2026-12-21")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.content[0].patientName").value("Asha Rao"))
                .andExpect(jsonPath("$.content[1].tokenNumber").value("T-002"))
                .andExpect(jsonPath("$.content[1].patientName").value("Rohan Shah"));
        mockMvc.perform(get("/api/reception/tokens").param("date", "2026-12-21").param("query", "Asha")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].tokenNumber").value("T-001"));
        mockMvc.perform(get("/api/reception/tokens").param("date", "2026-12-21")
                        .param("status", "WAITING").param("source", "APPOINTMENT")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(get("/api/reception/tokens").param("date", "2026-12-22")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/reception/tokens").param("source", "WALK_IN")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/reception/tokens/{id}", ashaTokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token.tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.qrPayload", startsWith("MQ1.")))
                .andExpect(jsonPath("$.qrImageDataUrl", startsWith("data:image/png;base64,")));

        // Both auto-issued tokens were audited.
        mockMvc.perform(get("/api/admin/audit-logs").param("action", "TOKEN_ISSUED")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].entityType").value("QUEUE_TOKEN"));
    }

    @Test
    void rescheduleAndCancelKeepTokensInSync() throws Exception {
        long[] chain = createCareChain();
        long doctorId = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long mondaySchedule = createSchedule(doctorId, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String receptionToken = seedReceptionistAndLogin();

        JsonNode appointment = book(ashaToken, doctorId, mondaySchedule, TODAY, "09:40");
        long appointmentId = appointment.get("id").asLong();

        JsonNode firstToken = listPatientTokens(ashaToken, "all").get("content").get(0);
        long firstTokenId = firstToken.get("id").asLong();
        assertThat(firstToken.get("tokenNumber").asText()).isEqualTo("T-001");
        String oldQrPayload = patientTokenDetail(ashaToken, firstTokenId).get("qrPayload").asText();

        // Move the appointment to a later slot the same day.
        mockMvc.perform(patchJson("/api/patients/me/appointments/" + appointmentId + "/reschedule", ashaToken,
                        Map.of("scheduleId", mondaySchedule, "appointmentDate", TODAY.toString(),
                                "startTime", "10:00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startTime", startsWith("10:00")));

        // The old token is voided and a new one is issued for the moved slot.
        mockMvc.perform(get("/api/patients/me/tokens").param("scope", "all")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].tokenNumber").value("T-002"))
                .andExpect(jsonPath("$.content[0].status").value("WAITING"))
                .andExpect(jsonPath("$.content[0].appointmentId").value(appointmentId))
                .andExpect(jsonPath("$.content[0].appointmentStartTime", startsWith("10:00")))
                .andExpect(jsonPath("$.content[1].tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.content[1].status").value("CANCELLED"))
                .andExpect(jsonPath("$.content[1].closeReason").value("Appointment rescheduled"))
                .andExpect(jsonPath("$.content[1].closedAt", notNullValue()));

        // The QR of the voided token can no longer be checked in.
        mockMvc.perform(post("/api/reception/check-ins/qr")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("qrPayload", oldQrPayload))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("This token has been cancelled and can no longer be checked in."));

        // Cancelling the appointment voids the replacement token as well.
        mockMvc.perform(patchJson("/api/patients/me/appointments/" + appointmentId + "/cancel", ashaToken,
                        Map.of("reason", "Recovered")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        JsonNode tokens = listPatientTokens(ashaToken, "all");
        assertThat(tokens.get("content")).hasSize(2);
        assertThat(tokens.get("content").get(0).get("tokenNumber").asText()).isEqualTo("T-002");
        assertThat(tokens.get("content").get(0).get("status").asText()).isEqualTo("CANCELLED");
        assertThat(tokens.get("content").get(0).get("closeReason").asText()).isEqualTo("Appointment cancelled");
        assertThat(tokens.get("content").get(1).get("status").asText()).isEqualTo("CANCELLED");

        long secondTokenId = tokens.get("content").get(0).get("id").asLong();
        mockMvc.perform(get("/api/patients/me/tokens/{id}", secondTokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token.status").value("CANCELLED"))
                .andExpect(jsonPath("$.qrPayload", nullValue()))
                .andExpect(jsonPath("$.qrImageDataUrl", nullValue()));

        // Cancelling a consultation creates two separate cancellation audits alongside the reschedule.
        mockMvc.perform(get("/api/admin/audit-logs").param("action", "TOKEN_CANCELLED")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].entityType").value("QUEUE_TOKEN"))
                .andExpect(jsonPath("$.content[0].details", containsString("Appointment cancelled")));
    }

    @Test
    void receptionChecksInWithQrAndRejectsQrReuse() throws Exception {
        long[] chain = createCareChain();
        long doctorId = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long mondaySchedule = createSchedule(doctorId, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String receptionToken = seedReceptionistAndLogin();

        book(ashaToken, doctorId, mondaySchedule, TODAY, "09:40");
        JsonNode tokenRow = listPatientTokens(ashaToken, "upcoming").get("content").get(0);
        long tokenId = tokenRow.get("id").asLong();
        String qrPayload = patientTokenDetail(ashaToken, tokenId).get("qrPayload").asText();

        mockMvc.perform(post("/api/reception/check-ins/qr")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("qrPayload", qrPayload))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkInId", notNullValue()))
                .andExpect(jsonPath("$.method").value("RECEPTION_QR"))
                .andExpect(jsonPath("$.message").value("Token T-001 verified and checked in."))
                .andExpect(jsonPath("$.checkedInByName").value("Ravi Reception"))
                .andExpect(jsonPath("$.checkedInAt", notNullValue()))
                .andExpect(jsonPath("$.token.id").value(tokenId))
                .andExpect(jsonPath("$.token.tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.token.status").value("CHECKED_IN"))
                .andExpect(jsonPath("$.token.checkedInAt", notNullValue()));

        // Presenting the same QR again is rejected for reception and for the kiosk.
        mockMvc.perform(post("/api/reception/check-ins/qr")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("qrPayload", qrPayload))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This token has already been checked in."));
        mockMvc.perform(post("/api/kiosk/check-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("qrPayload", qrPayload))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This token has already been checked in."));

        // The spent token no longer exposes a QR and shows its check-in summary.
        mockMvc.perform(get("/api/patients/me/tokens/{id}", tokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token.status").value("CHECKED_IN"))
                .andExpect(jsonPath("$.qrPayload", nullValue()))
                .andExpect(jsonPath("$.qrImageDataUrl", nullValue()))
                .andExpect(jsonPath("$.checkIn.method").value("RECEPTION_QR"))
                .andExpect(jsonPath("$.checkIn.checkedInAt", notNullValue()))
                .andExpect(jsonPath("$.checkIn.checkedInByName").value("Ravi Reception"));

        // A checked-in token is still part of the patient's upcoming tokens.
        mockMvc.perform(get("/api/patients/me/tokens").param("scope", "upcoming")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].status").value("CHECKED_IN"));

        mockMvc.perform(get("/api/admin/audit-logs").param("action", "TOKEN_CHECKED_IN")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].entityType").value("QUEUE_TOKEN"))
                .andExpect(jsonPath("$.content[0].userEmail").value(RECEPTION_EMAIL))
                .andExpect(jsonPath("$.content[0].details", containsString("RECEPTION_QR")));

        assertThat(checkInRepository.existsByTokenId(tokenId)).isTrue();
        assertThat(queueTokenRepository.findById(tokenId).orElseThrow().getStatus())
                .isEqualTo(TokenStatus.CHECKED_IN);
    }

    @Test
    void kioskCheckInIsPublicAndHidesPatientIdentity() throws Exception {
        long[] chain = createCareChain();
        long doctorId = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long mondaySchedule = createSchedule(doctorId, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        String rohanToken = registerPatient("Rohan Shah", PATIENT2_EMAIL);

        book(rohanToken, doctorId, mondaySchedule, TODAY, "09:40");
        long tokenId = listPatientTokens(rohanToken, "upcoming").get("content").get(0).get("id").asLong();
        String qrPayload = patientTokenDetail(rohanToken, tokenId).get("qrPayload").asText();

        // The kiosk endpoint is anonymous: no Authorization header is sent.
        MvcResult result = mockMvc.perform(post("/api/kiosk/check-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("qrPayload", qrPayload))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.doctorName").value("Dr. Vikram Mehta"))
                .andExpect(jsonPath("$.departmentName").value("Cardiology"))
                .andExpect(jsonPath("$.branchName").value("Main Branch"))
                .andExpect(jsonPath("$.hospitalName").value("Sunrise Hospital"))
                .andExpect(jsonPath("$.tokenDate").value("2026-12-21"))
                .andExpect(jsonPath("$.status").value("CHECKED_IN"))
                .andExpect(jsonPath("$.checkedInAt", notNullValue()))
                .andExpect(jsonPath("$.message", containsString("Checked in successfully")))
                .andExpect(jsonPath("$.patientName").doesNotExist())
                .andExpect(jsonPath("$.patientPhone").doesNotExist())
                .andExpect(jsonPath("$.patientId").doesNotExist())
                .andReturn();

        String kioskBody = result.getResponse().getContentAsString();
        assertThat(kioskBody).doesNotContain("Rohan").doesNotContain("patient");

        // Reuse at the kiosk is rejected, as are malformed and tampered payloads.
        mockMvc.perform(post("/api/kiosk/check-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("qrPayload", qrPayload))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This token has already been checked in."));
        mockMvc.perform(post("/api/kiosk/check-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("qrPayload", "hello-world"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("This QR code is not valid for MediQueue."));

        char last = qrPayload.charAt(qrPayload.length() - 1);
        char flipped = last == 'A' ? 'B' : 'A';
        String tampered = qrPayload.substring(0, qrPayload.length() - 1) + flipped;
        mockMvc.perform(post("/api/kiosk/check-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("qrPayload", tampered))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("This QR code is not valid for MediQueue."));
        mockMvc.perform(post("/api/kiosk/check-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("qrPayload", "   "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.qrPayload", notNullValue()));

        // The kiosk check-in is audited anonymously with the kiosk method recorded.
        mockMvc.perform(get("/api/admin/audit-logs").param("action", "TOKEN_CHECKED_IN")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].userEmail", nullValue()))
                .andExpect(jsonPath("$.content[0].details", containsString("KIOSK_QR")));

        assertThat(queueTokenRepository.findById(tokenId).orElseThrow().getStatus())
                .isEqualTo(TokenStatus.CHECKED_IN);
    }

    @Test
    void manualCheckInWalkInTokensAndRoleSeparation() throws Exception {
        long[] chain = createCareChain();
        long doctor1Id = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long mondaySchedule = createSchedule(doctor1Id, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        long doctor2Id = createDoctor(chain[2], "Dr. Test Two", DOCTOR2_EMAIL).get("id").asLong();
        createSchedule(doctor2Id, 2, "09:00", "11:00", 20, 6); // Tuesdays only
        long doctor3Id = createDoctor(chain[2], "Dr. Test Three", DOCTOR3_EMAIL).get("id").asLong();
        createSchedule(doctor3Id, 1, "09:00", "10:00", 30, 1); // Mondays, capacity 1

        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String rohanToken = registerPatient("Rohan Shah", PATIENT2_EMAIL);
        String receptionToken = seedReceptionistAndLogin();
        String doctorToken = login(DOCTOR1_EMAIL, DOCTOR_PASSWORD);

        book(ashaToken, doctor1Id, mondaySchedule, TODAY, "09:40");
        JsonNode tokenRow = listPatientTokens(ashaToken, "upcoming").get("content").get(0);
        long tokenId = tokenRow.get("id").asLong();

        // Manual check-in for a patient without a scannable QR.
        mockMvc.perform(patch("/api/reception/tokens/{id}/check-in", tokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.method").value("RECEPTION_MANUAL"))
                .andExpect(jsonPath("$.message").value("Token T-001 checked in manually."))
                .andExpect(jsonPath("$.checkedInByName").value("Ravi Reception"))
                .andExpect(jsonPath("$.token.status").value("CHECKED_IN"));
        mockMvc.perform(patch("/api/reception/tokens/{id}/check-in", tokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This token has already been checked in."));

        long ashaPatientId = lookupPatientId(receptionToken, "Asha");
        long rohanPatientId = lookupPatientId(receptionToken, "Rohan");

        // Walk-in token: issued and checked in immediately for today.
        mockMvc.perform(post("/api/reception/tokens/walk-in")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("patientId", rohanPatientId, "doctorId", doctor1Id))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token.tokenNumber").value("T-002"))
                .andExpect(jsonPath("$.token.sequenceNumber").value(2))
                .andExpect(jsonPath("$.token.tokenDate").value("2026-12-21"))
                .andExpect(jsonPath("$.token.source").value("WALK_IN"))
                .andExpect(jsonPath("$.token.status").value("CHECKED_IN"))
                .andExpect(jsonPath("$.token.appointmentId", nullValue()))
                .andExpect(jsonPath("$.token.appointmentDate", nullValue()))
                .andExpect(jsonPath("$.token.patientName").value("Rohan Shah"))
                .andExpect(jsonPath("$.token.doctorName").value("Dr. Vikram Mehta"))
                .andExpect(jsonPath("$.token.checkedInAt", notNullValue()))
                .andExpect(jsonPath("$.qrPayload", nullValue()))
                .andExpect(jsonPath("$.qrImageDataUrl", nullValue()))
                .andExpect(jsonPath("$.checkIn.method").value("WALK_IN"))
                .andExpect(jsonPath("$.checkIn.checkedInByName").value("Ravi Reception"));

        mockMvc.perform(get("/api/reception/tokens").param("date", "2026-12-21").param("source", "WALK_IN")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].tokenNumber").value("T-002"))
                .andExpect(jsonPath("$.content[0].patientName").value("Rohan Shah"));
        mockMvc.perform(get("/api/reception/tokens").param("date", "2026-12-21")
                        .param("status", "CHECKED_IN")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(get("/api/reception/tokens").param("date", "2026-12-21").param("query", "T-002")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].tokenNumber").value("T-002"));

        // Walk-in for a doctor with no consultation hours today is rejected.
        mockMvc.perform(post("/api/reception/tokens/walk-in")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("patientId", rohanPatientId, "doctorId", doctor2Id))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("has no consultation hours today")));

        // Doctor 3 can issue one token per Monday; the second walk-in hits the daily limit.
        mockMvc.perform(post("/api/reception/tokens/walk-in")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("patientId", ashaPatientId, "doctorId", doctor3Id))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token.tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.token.doctorName").value("Dr. Test Three"));
        mockMvc.perform(post("/api/reception/tokens/walk-in")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("patientId", rohanPatientId, "doctorId", doctor3Id))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("token limit")))
                .andExpect(jsonPath("$.message", containsString("1 tokens")));
        mockMvc.perform(post("/api/reception/tokens/walk-in")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("patientId", 999999L, "doctorId", doctor1Id))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Patient not found."));
        mockMvc.perform(post("/api/reception/tokens/walk-in")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("doctorId", doctor1Id))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.patientId", notNullValue()));

        // Role separation across token and check-in endpoints.
        mockMvc.perform(get("/api/reception/tokens")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/reception/check-ins/qr")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("qrPayload", "MQ1.1.x.y"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/patients/me/tokens")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reception/tokens")
                        .header(HttpHeaders.AUTHORIZATION, bearer(doctorToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/patients/me/tokens"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/reception/tokens/walk-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("patientId", rohanPatientId, "doctorId", doctor1Id))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void appointmentStatusUpdatesSyncTokenStatusAndCheckInWindow() throws Exception {
        long[] chain = createCareChain();
        long doctor1Id = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long mondaySchedule = createSchedule(doctor1Id, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        long tuesdaySchedule = createSchedule(doctor1Id, 2, "09:00", "11:00", 20, 6).get("id").asLong();
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String rohanToken = registerPatient("Rohan Shah", PATIENT2_EMAIL);
        String receptionToken = seedReceptionistAndLogin();
        String doctorToken = login(DOCTOR1_EMAIL, DOCTOR_PASSWORD);

        // Doctor completes Asha's visit: her token closes as COMPLETED and its QR is spent.
        JsonNode ashaAppointment = book(ashaToken, doctor1Id, mondaySchedule, TODAY, "09:40");
        long ashaTokenId = listPatientTokens(ashaToken, "upcoming").get("content").get(0).get("id").asLong();
        String ashaQr = patientTokenDetail(ashaToken, ashaTokenId).get("qrPayload").asText();

        mockMvc.perform(patch("/api/doctor/appointments/{id}/status", ashaAppointment.get("id").asLong())
                        .header(HttpHeaders.AUTHORIZATION, bearer(doctorToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "COMPLETED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(get("/api/patients/me/tokens/{id}", ashaTokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token.status").value("COMPLETED"))
                .andExpect(jsonPath("$.token.closedAt", notNullValue()))
                .andExpect(jsonPath("$.token.closeReason").value("Appointment completed"))
                .andExpect(jsonPath("$.qrPayload", nullValue()));

        mockMvc.perform(post("/api/reception/check-ins/qr")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("qrPayload", ashaQr))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This token has already been checked in."));

        // Reception marks Rohan's visit as no-show: his token closes as NO_SHOW.
        JsonNode rohanAppointment = book(rohanToken, doctor1Id, mondaySchedule, TODAY, "10:00");
        mockMvc.perform(patch("/api/reception/appointments/{id}/status", rohanAppointment.get("id").asLong())
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "NO_SHOW"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NO_SHOW"));

        mockMvc.perform(get("/api/patients/me/tokens").param("scope", "all")
                        .header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].tokenNumber").value("T-002"))
                .andExpect(jsonPath("$.content[0].status").value("NO_SHOW"))
                .andExpect(jsonPath("$.content[0].closeReason").value("Appointment marked no-show"))
                .andExpect(jsonPath("$.content[0].closedAt", notNullValue()));

        // A token for a future date is issued right away, with the sequence reset for the new day,
        // but check-in only opens on the token date.
        book(rohanToken, doctor1Id, tuesdaySchedule, TOMORROW, "09:00");
        mockMvc.perform(get("/api/patients/me/tokens").param("scope", "upcoming")
                        .header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.content[0].tokenDate").value("2026-12-22"))
                .andExpect(jsonPath("$.content[0].status").value("WAITING"));
        long futureTokenId = listPatientTokens(rohanToken, "upcoming")
                .get("content").get(0).get("id").asLong();
        String futureQr = patientTokenDetail(rohanToken, futureTokenId).get("qrPayload").asText();

        mockMvc.perform(post("/api/reception/check-ins/qr")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("qrPayload", futureQr))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Check-in opens on 22 Dec 2026."));

        mockMvc.perform(get("/api/admin/audit-logs").param("action", "TOKEN_STATUS_UPDATED")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
    }
}
