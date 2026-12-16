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
import com.mediqueue.mediqueue.entity.Appointment;
import com.mediqueue.mediqueue.entity.AppointmentStatus;
import com.mediqueue.mediqueue.entity.AuditLog;
import com.mediqueue.mediqueue.entity.QueueEvent;
import com.mediqueue.mediqueue.entity.QueueEventType;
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
class QueueIntegrationTest {

    private static final String DOCTOR_PASSWORD = "Doctor123";
    private static final String DOCTOR1_EMAIL = "dr.vikram.mehta@mediqueue.test";
    private static final String DOCTOR2_EMAIL = "dr.test2@mediqueue.test";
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
        body.put("reason", "Queue test visit");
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
        JsonNode content = readBody(result).get("content");
        // Newest token first; tests booking a single token per patient get that token.
        return content.get(0).get("id").asLong();
    }

    private void manualCheckIn(String receptionToken, long tokenId) throws Exception {
        mockMvc.perform(patch("/api/reception/tokens/{id}/check-in", tokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk());
    }

    private MockHttpServletRequestBuilder postJson(String url, String token, Object body) throws Exception {
        MockHttpServletRequestBuilder builder = post(url).contentType(MediaType.APPLICATION_JSON)
                .content(json(body));
        if (token != null) {
            builder.header(HttpHeaders.AUTHORIZATION, bearer(token));
        }
        return builder;
    }

    private MockHttpServletRequestBuilder doctorPost(String url, String doctorToken) {
        return post(url).header(HttpHeaders.AUTHORIZATION, bearer(doctorToken));
    }

    private List<String> auditActions() {
        return auditLogRepository.findAll().stream().map(AuditLog::getAction).toList();
    }

    private List<QueueEventType> eventTypes(long doctorId) {
        return queueEventRepository
                .findTop20ByDoctorIdAndTokenDateOrderByCreatedAtDescIdDesc(doctorId, TODAY).stream()
                .map(QueueEvent::getEventType)
                .toList();
    }

    // ---- tests ----

    @Test
    void doctorLiveQueueFlow_callsRecallsStartsAndCompletesConsultation() throws Exception {
        long[] chain = createCareChain();
        long doctorId = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long mondaySchedule = createSchedule(doctorId, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String rohanToken = registerPatient("Rohan Shah", PATIENT2_EMAIL);
        String receptionToken = seedReceptionistAndLogin();
        String doctorToken = login(DOCTOR1_EMAIL, DOCTOR_PASSWORD);

        JsonNode ashaAppointment = book(ashaToken, doctorId, mondaySchedule, TODAY, "09:40");
        long ashaAppointmentId = ashaAppointment.get("id").asLong();
        book(rohanToken, doctorId, mondaySchedule, TODAY, "10:00");
        long ashaTokenId = patientTokenId(ashaToken);
        long rohanTokenId = patientTokenId(rohanToken);

        // Before check-in: both tokens are WAITING and nobody can be called yet.
        mockMvc.perform(get("/api/doctor/queue").header(HttpHeaders.AUTHORIZATION, bearer(doctorToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenDate").value("2026-12-21"))
                .andExpect(jsonPath("$.doctorName").value("Dr. Vikram Mehta"))
                .andExpect(jsonPath("$.hospitalName").value("Sunrise Hospital"))
                .andExpect(jsonPath("$.branchName").value("Main Branch"))
                .andExpect(jsonPath("$.departmentName").value("Cardiology"))
                .andExpect(jsonPath("$.consultationDurationMinutes").value(20))
                .andExpect(jsonPath("$.waitingQueue", hasSize(0)))
                .andExpect(jsonPath("$.notCheckedIn", hasSize(2)))
                .andExpect(jsonPath("$.notCheckedIn[0].tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.notCheckedIn[0].patientName").value("Asha Rao"))
                .andExpect(jsonPath("$.canCallNext").value(false))
                .andExpect(jsonPath("$.canStartConsultation").value(false));

        mockMvc.perform(doctorPost("/api/doctor/queue/call-next", doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("There are no checked-in patients waiting in the queue."));

        // Reception checks both patients in.
        manualCheckIn(receptionToken, ashaTokenId);
        manualCheckIn(receptionToken, rohanTokenId);

        mockMvc.perform(get("/api/doctor/queue").header(HttpHeaders.AUTHORIZATION, bearer(doctorToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.waitingQueue", hasSize(2)))
                .andExpect(jsonPath("$.waitingQueue[0].tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.waitingQueue[0].status").value("CHECKED_IN"))
                .andExpect(jsonPath("$.waitingQueue[0].called").value(false))
                .andExpect(jsonPath("$.waitingQueue[0].patientName").value("Asha Rao"))
                .andExpect(jsonPath("$.notCheckedIn", hasSize(0)))
                .andExpect(jsonPath("$.canCallNext").value(true))
                .andExpect(jsonPath("$.snapshot.type").value("QUEUE_UPDATED"))
                .andExpect(jsonPath("$.snapshot.counts.checkedIn").value(2))
                .andExpect(jsonPath("$.snapshot.counts.waiting").value(2));

        // Call next -> T-001 is called.
        mockMvc.perform(doctorPost("/api/doctor/queue/call-next", doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.called.tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.called.sequenceNumber").value(1))
                .andExpect(jsonPath("$.called.called").value(true))
                .andExpect(jsonPath("$.called.callCount").value(1))
                .andExpect(jsonPath("$.called.calledAt", notNullValue()))
                .andExpect(jsonPath("$.waitingQueue", hasSize(1)))
                .andExpect(jsonPath("$.waitingQueue[0].tokenNumber").value("T-002"))
                .andExpect(jsonPath("$.canCallNext").value(false))
                .andExpect(jsonPath("$.canRecall").value(true))
                .andExpect(jsonPath("$.canSkip").value(true))
                .andExpect(jsonPath("$.canStartConsultation").value(true))
                .andExpect(jsonPath("$.canCompleteConsultation").value(false))
                .andExpect(jsonPath("$.snapshot.called.tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.snapshot.queue", hasSize(2)))
                .andExpect(jsonPath("$.snapshot.queue[0].tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.snapshot.queue[0].called").value(true))
                .andExpect(jsonPath("$.snapshot.queue[1].tokenNumber").value("T-002"))
                .andExpect(jsonPath("$.snapshot.queue[1].called").value(false))
                .andExpect(jsonPath("$.snapshot.counts.waiting").value(1))
                .andExpect(jsonPath("$.snapshot.counts.called").value(1))
                .andExpect(jsonPath("$.snapshot.lastEvent.eventType").value("TOKEN_CALLED"))
                .andExpect(jsonPath("$.snapshot.lastEvent.tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.recentEvents[0].eventType").value("TOKEN_CALLED"))
                .andExpect(jsonPath("$.recentEvents[0].actorName").value("Dr. Vikram Mehta"))
                .andExpect(jsonPath("$.recentEvents[0].actorRole").value("DOCTOR"));

        // Recall increments the call counter.
        mockMvc.perform(doctorPost("/api/doctor/queue/recall", doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.called.tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.called.callCount").value(2))
                .andExpect(jsonPath("$.snapshot.called.callCount").value(2))
                .andExpect(jsonPath("$.snapshot.lastEvent.eventType").value("TOKEN_RECALLED"));

        // Rohan is still waiting behind the called patient.
        mockMvc.perform(get("/api/patients/me/tokens/{id}/queue", rohanTokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inLiveQueue").value(true))
                .andExpect(jsonPath("$.patientsAhead").value(1))
                .andExpect(jsonPath("$.estimatedWaitMinutes").value(20))
                .andExpect(jsonPath("$.positionLabel").value("1 patient ahead of you."));

        // Start consultation -> T-001 is IN_CONSULTATION.
        mockMvc.perform(doctorPost("/api/doctor/queue/start-consultation", doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nowServing.tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.nowServing.status").value("IN_CONSULTATION"))
                .andExpect(jsonPath("$.nowServing.consultationStartedAt", notNullValue()))
                .andExpect(jsonPath("$.called", nullValue()))
                .andExpect(jsonPath("$.canCompleteConsultation").value(true))
                .andExpect(jsonPath("$.canCallNext").value(false))
                .andExpect(jsonPath("$.snapshot.nowServing.tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.snapshot.called", nullValue()))
                .andExpect(jsonPath("$.snapshot.counts.inConsultation").value(1))
                .andExpect(jsonPath("$.snapshot.lastEvent.eventType").value("CONSULTATION_STARTED"));

        // Asha tracks her own live status.
        mockMvc.perform(get("/api/patients/me/tokens/{id}/queue", ashaTokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_CONSULTATION"))
                .andExpect(jsonPath("$.inLiveQueue").value(true))
                .andExpect(jsonPath("$.patientsAhead").value(0))
                .andExpect(jsonPath("$.estimatedWaitMinutes").value(0))
                .andExpect(jsonPath("$.positionLabel").value("You are with the doctor now."))
                .andExpect(jsonPath("$.snapshot.nowServing.tokenNumber").value("T-001"));

        // Complete consultation -> token + linked appointment become COMPLETED.
        mockMvc.perform(doctorPost("/api/doctor/queue/complete-consultation", doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nowServing", nullValue()))
                .andExpect(jsonPath("$.canCallNext").value(true))
                .andExpect(jsonPath("$.canCompleteConsultation").value(false))
                .andExpect(jsonPath("$.recentlyClosed[0].tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.recentlyClosed[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$.recentlyClosed[0].closeReason").value("Consultation completed"))
                .andExpect(jsonPath("$.snapshot.counts.completed").value(1))
                .andExpect(jsonPath("$.snapshot.counts.waiting").value(1))
                .andExpect(jsonPath("$.snapshot.lastEvent.eventType").value("CONSULTATION_COMPLETED"));

        Appointment appointment = appointmentRepository.findById(ashaAppointmentId).orElseThrow();
        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.COMPLETED);
        assertThat(queueTokenRepository.findById(ashaTokenId).orElseThrow().getStatus())
                .isEqualTo(TokenStatus.COMPLETED);
        assertThat(queueTokenRepository.findById(ashaTokenId).orElseThrow().getConsultationCompletedAt())
                .isEqualTo(FIXED_INSTANT);
        assertThat(queueTokenRepository.findById(rohanTokenId).orElseThrow().getStatus())
                .isEqualTo(TokenStatus.CHECKED_IN);

        assertThat(eventTypes(doctorId)).containsExactlyInAnyOrder(
                QueueEventType.TOKEN_CALLED, QueueEventType.TOKEN_RECALLED,
                QueueEventType.CONSULTATION_STARTED, QueueEventType.CONSULTATION_COMPLETED);
        List<String> actions = auditActions();
        assertThat(actions).contains("QUEUE_TOKEN_CALLED", "QUEUE_TOKEN_RECALLED", "CONSULTATION_STARTED",
                "CONSULTATION_COMPLETED", "APPOINTMENT_COMPLETED");

        mockMvc.perform(get("/api/patients/me/tokens/{id}/queue", ashaTokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.inLiveQueue").value(false))
                .andExpect(jsonPath("$.patientsAhead", nullValue()))
                .andExpect(jsonPath("$.positionLabel").value("Consultation completed."));
    }

    @Test
    void skipFlow_usesDefaultOrCustomReasonAndReleasesTheQueue() throws Exception {
        long[] chain = createCareChain();
        long doctorId = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long mondaySchedule = createSchedule(doctorId, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String rohanToken = registerPatient("Rohan Shah", PATIENT2_EMAIL);
        String receptionToken = seedReceptionistAndLogin();
        String doctorToken = login(DOCTOR1_EMAIL, DOCTOR_PASSWORD);

        book(ashaToken, doctorId, mondaySchedule, TODAY, "09:40");
        book(rohanToken, doctorId, mondaySchedule, TODAY, "10:00");
        manualCheckIn(receptionToken, patientTokenId(ashaToken));
        manualCheckIn(receptionToken, patientTokenId(rohanToken));

        // Nothing called yet -> skipping is rejected.
        mockMvc.perform(doctorPost("/api/doctor/queue/skip", doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("No patient is currently called. Call the next patient first."));

        // Call T-001 and skip without a reason -> default reason recorded.
        mockMvc.perform(doctorPost("/api/doctor/queue/call-next", doctorToken)).andExpect(status().isOk());
        mockMvc.perform(doctorPost("/api/doctor/queue/skip", doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.called", nullValue()))
                .andExpect(jsonPath("$.canCallNext").value(true))
                .andExpect(jsonPath("$.recentlyClosed[0].tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.recentlyClosed[0].status").value("SKIPPED"))
                .andExpect(jsonPath("$.recentlyClosed[0].closeReason")
                        .value("Patient did not respond when called"))
                .andExpect(jsonPath("$.snapshot.counts.skipped").value(1))
                .andExpect(jsonPath("$.snapshot.lastEvent.eventType").value("TOKEN_SKIPPED"));

        QueueEvent skippedEvent = queueEventRepository
                .findTop20ByDoctorIdAndTokenDateOrderByCreatedAtDescIdDesc(doctorId, TODAY).stream()
                .filter(event -> event.getEventType() == QueueEventType.TOKEN_SKIPPED)
                .findFirst().orElseThrow();
        assertThat(skippedEvent.getFromStatus()).isEqualTo(TokenStatus.CHECKED_IN);
        assertThat(skippedEvent.getToStatus()).isEqualTo(TokenStatus.SKIPPED);
        assertThat(skippedEvent.getNote()).isEqualTo("Patient did not respond when called");
        assertThat(skippedEvent.getSequenceNumber()).isEqualTo(1);

        // Call T-002 and skip with a trimmed custom reason.
        mockMvc.perform(doctorPost("/api/doctor/queue/call-next", doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.called.tokenNumber").value("T-002"));
        mockMvc.perform(postJson("/api/doctor/queue/skip", doctorToken, Map.of("reason", "  Patient stepped out  ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.called", nullValue()))
                .andExpect(jsonPath("$.waitingQueue", hasSize(0)))
                .andExpect(jsonPath("$.canCallNext").value(false))
                .andExpect(jsonPath("$.recentlyClosed[0].tokenNumber").value("T-002"))
                .andExpect(jsonPath("$.recentlyClosed[0].closeReason").value("Patient stepped out"))
                .andExpect(jsonPath("$.recentlyClosed[1].tokenNumber").value("T-001"));
        assertThat(auditActions()).contains("QUEUE_TOKEN_SKIPPED");
    }

    @Test
    void queueActionErrorPaths_returnAccurateStatusesAndFieldErrors() throws Exception {
        long[] chain = createCareChain();
        long doctorId = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long mondaySchedule = createSchedule(doctorId, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String receptionToken = seedReceptionistAndLogin();
        String doctorToken = login(DOCTOR1_EMAIL, DOCTOR_PASSWORD);

        mockMvc.perform(doctorPost("/api/doctor/queue/start-consultation", doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Call a patient before starting the consultation."));
        mockMvc.perform(doctorPost("/api/doctor/queue/complete-consultation", doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("No consultation is currently in progress."));
        mockMvc.perform(doctorPost("/api/doctor/queue/recall", doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("No patient is currently called. Call the next patient first."));

        book(ashaToken, doctorId, mondaySchedule, TODAY, "09:40");
        manualCheckIn(receptionToken, patientTokenId(ashaToken));

        mockMvc.perform(doctorPost("/api/doctor/queue/call-next", doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.called.tokenNumber").value("T-001"));

        // Calling again while T-001 is still called -> 409.
        mockMvc.perform(doctorPost("/api/doctor/queue/call-next", doctorToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("Token T-001 is already called. Start the consultation, recall or skip it first."));

        // Oversized skip reason -> 400 validation error with fieldErrors.
        mockMvc.perform(postJson("/api/doctor/queue/skip", doctorToken, Map.of("reason", "x".repeat(250))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.reason")
                        .value("Reason must be at most 200 characters."));

        mockMvc.perform(doctorPost("/api/doctor/queue/start-consultation", doctorToken))
                .andExpect(status().isOk());

        // Already in consultation -> call next and start again conflict.
        mockMvc.perform(doctorPost("/api/doctor/queue/call-next", doctorToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Complete the current consultation for token T-001 before calling the next patient."));
        mockMvc.perform(doctorPost("/api/doctor/queue/start-consultation", doctorToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A consultation is already in progress for token T-001."));
    }

    @Test
    void receptionBoardAndRoleBasedAccessControl() throws Exception {
        long[] chain = createCareChain();
        long doctor1Id = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long doctor2Id = createDoctor(chain[2], "Dr. Test Two", DOCTOR2_EMAIL).get("id").asLong();
        long mondaySchedule = createSchedule(doctor1Id, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String rohanToken = registerPatient("Rohan Shah", PATIENT2_EMAIL);
        String receptionToken = seedReceptionistAndLogin();
        String doctorToken = login(DOCTOR1_EMAIL, DOCTOR_PASSWORD);

        book(ashaToken, doctor1Id, mondaySchedule, TODAY, "09:40");
        book(rohanToken, doctor1Id, mondaySchedule, TODAY, "10:00");
        manualCheckIn(receptionToken, patientTokenId(ashaToken));

        // Role matrix.
        mockMvc.perform(get("/api/doctor/queue")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/doctor/queue").header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/doctor/queue").header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reception/queue")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/reception/queue").header(HttpHeaders.AUTHORIZATION, bearer(doctorToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reception/queue").header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(doctorPost("/api/reception/queue/" + doctor1Id + "/call-next", doctorToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/doctor/queue/call-next").header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/patients/me/tokens/1/queue").header(HttpHeaders.AUTHORIZATION, bearer(doctorToken)))
                .andExpect(status().isForbidden());

        // Reception board lists both enabled doctors for today.
        MvcResult boardResult = mockMvc.perform(get("/api/reception/queue")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenDate").value("2026-12-21"))
                .andExpect(jsonPath("$.doctors", hasSize(2)))
                .andExpect(jsonPath("$.serverTime", notNullValue()))
                .andReturn();
        JsonNode board = readBody(boardResult);
        JsonNode doctor1View = null;
        for (JsonNode view : board.get("doctors")) {
            if (view.get("doctorId").asLong() == doctor1Id) {
                doctor1View = view;
            }
        }
        assertThat(doctor1View).isNotNull();
        assertThat(doctor1View.get("doctorName").asText()).isEqualTo("Dr. Vikram Mehta");
        assertThat(doctor1View.get("waitingQueue")).hasSize(1);
        assertThat(doctor1View.get("waitingQueue").get(0).get("tokenNumber").asText()).isEqualTo("T-001");
        assertThat(doctor1View.get("notCheckedIn")).hasSize(1);
        assertThat(doctor1View.get("notCheckedIn").get(0).get("patientName").asText()).isEqualTo("Rohan Shah");
        assertThat(doctor1View.get("canCallNext").asBoolean()).isTrue();

        // Snapshot inside staff views is privacy-safe and the kiosk-facing broadcast shape.
        JsonNode snapshot = doctor1View.get("snapshot");
        assertThat(snapshot.get("type").asText()).isEqualTo("QUEUE_UPDATED");
        assertThat(snapshot.toString()).doesNotContain("Asha", "Rohan", PATIENT1_EMAIL, PATIENT2_EMAIL,
                "patientName", "patientPhone", "patientId");

        // Single-doctor filter returns only that doctor (doctor2 has no tokens).
        mockMvc.perform(get("/api/reception/queue")
                        .param("doctorId", String.valueOf(doctor2Id))
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.doctors", hasSize(1)))
                .andExpect(jsonPath("$.doctors[0].doctorId").value(doctor2Id))
                .andExpect(jsonPath("$.doctors[0].canCallNext").value(false));
        mockMvc.perform(get("/api/reception/queue")
                        .param("doctorId", "999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Doctor not found."));

        // Reception calls, recalls and skips for the doctor.
        mockMvc.perform(post("/api/reception/queue/{doctorId}/call-next", doctor1Id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.called.tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.recentEvents[0].actorName").value("Ravi Reception"))
                .andExpect(jsonPath("$.recentEvents[0].actorRole").value("RECEPTIONIST"));
        mockMvc.perform(post("/api/reception/queue/{doctorId}/recall", doctor1Id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.called.callCount").value(2));
        mockMvc.perform(post("/api/reception/queue/{doctorId}/skip", doctor1Id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.called", nullValue()))
                .andExpect(jsonPath("$.recentlyClosed[0].status").value("SKIPPED"));
        assertThat(auditActions()).contains("QUEUE_TOKEN_CALLED", "QUEUE_TOKEN_RECALLED", "QUEUE_TOKEN_SKIPPED");
        assertThat(eventTypes(doctor1Id)).containsExactlyInAnyOrder(
                QueueEventType.TOKEN_CALLED, QueueEventType.TOKEN_RECALLED, QueueEventType.TOKEN_SKIPPED);
    }

    @Test
    void patientQueueTracking_reportsPositionEstimateAndEnforcesOwnership() throws Exception {
        long[] chain = createCareChain();
        long doctorId = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long mondaySchedule = createSchedule(doctorId, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        long tuesdaySchedule = createSchedule(doctorId, 2, "09:00", "11:00", 20, 4).get("id").asLong();
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String rohanToken = registerPatient("Rohan Shah", PATIENT2_EMAIL);
        String receptionToken = seedReceptionistAndLogin();
        String doctorToken = login(DOCTOR1_EMAIL, DOCTOR_PASSWORD);

        book(ashaToken, doctorId, mondaySchedule, TODAY, "09:40");
        book(rohanToken, doctorId, mondaySchedule, TODAY, "10:00");
        long ashaTokenId = patientTokenId(ashaToken);
        long rohanTokenId = patientTokenId(rohanToken);

        // Waiting (not checked in yet) on the token day.
        mockMvc.perform(get("/api/patients/me/tokens/{id}/queue", ashaTokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITING"))
                .andExpect(jsonPath("$.inLiveQueue").value(false))
                .andExpect(jsonPath("$.patientsAhead", nullValue()))
                .andExpect(jsonPath("$.estimatedWaitMinutes", nullValue()))
                .andExpect(jsonPath("$.positionLabel").value(containsString("Not checked in yet")))
                .andExpect(jsonPath("$.snapshot.counts.notCheckedIn").value(2));

        manualCheckIn(receptionToken, ashaTokenId);
        manualCheckIn(receptionToken, rohanTokenId);

        // First checked-in patient is next in line.
        mockMvc.perform(get("/api/patients/me/tokens/{id}/queue", ashaTokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inLiveQueue").value(true))
                .andExpect(jsonPath("$.patientsAhead").value(0))
                .andExpect(jsonPath("$.estimatedWaitMinutes").value(0))
                .andExpect(jsonPath("$.positionLabel").value("You are next in line."));

        mockMvc.perform(doctorPost("/api/doctor/queue/call-next", doctorToken)).andExpect(status().isOk());

        // Asha has been called; Rohan is one patient behind (20 minute consult slot).
        mockMvc.perform(get("/api/patients/me/tokens/{id}/queue", ashaTokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inLiveQueue").value(true))
                .andExpect(jsonPath("$.patientsAhead").value(0))
                .andExpect(jsonPath("$.positionLabel").value(containsString("has been called")));
        mockMvc.perform(get("/api/patients/me/tokens/{id}/queue", rohanTokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(rohanToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.patientsAhead").value(1))
                .andExpect(jsonPath("$.estimatedWaitMinutes").value(20))
                .andExpect(jsonPath("$.averageConsultationMinutes").value(20))
                .andExpect(jsonPath("$.positionLabel").value("1 patient ahead of you."))
                .andExpect(jsonPath("$.snapshot.called.tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.snapshot.queue[0].tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.snapshot.queue[1].tokenNumber").value("T-002"));

        // Another patient's token is invisible (404, not 403).
        mockMvc.perform(get("/api/patients/me/tokens/{id}/queue", rohanTokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Token not found."));
        mockMvc.perform(get("/api/patients/me/tokens/999999/queue")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Token not found."));

        // A future token explains when live tracking opens.
        book(ashaToken, doctorId, tuesdaySchedule, TOMORROW, "09:00");
        MvcResult tokensResult = mockMvc.perform(get("/api/patients/me/tokens")
                        .param("scope", "upcoming")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andReturn();
        long tomorrowTokenId = -1;
        for (JsonNode token : readBody(tokensResult).get("content")) {
            if (token.get("tokenDate").asText().equals("2026-12-22")) {
                tomorrowTokenId = token.get("id").asLong();
            }
        }
        assertThat(tomorrowTokenId).isPositive();
        mockMvc.perform(get("/api/patients/me/tokens/{id}/queue", tomorrowTokenId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenDate").value("2026-12-22"))
                .andExpect(jsonPath("$.inLiveQueue").value(false))
                .andExpect(jsonPath("$.positionLabel")
                        .value("Live queue tracking opens on 22 Dec 2026. Check in on that day to join the queue."))
                .andExpect(jsonPath("$.snapshot.tokenDate").value("2026-12-22"))
                .andExpect(jsonPath("$.snapshot.counts.notCheckedIn").value(1));
    }

    @Test
    void publicKioskQueueEndpoints_areAnonymousAndPrivacySafe() throws Exception {
        long[] chain = createCareChain();
        long doctorId = createDoctor(chain[2], "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        createDoctor(chain[2], "Dr. Test Two", DOCTOR2_EMAIL);
        long mondaySchedule = createSchedule(doctorId, 1, "09:00", "12:00", 20, 6).get("id").asLong();
        String ashaToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String receptionToken = seedReceptionistAndLogin();
        String doctorToken = login(DOCTOR1_EMAIL, DOCTOR_PASSWORD);

        book(ashaToken, doctorId, mondaySchedule, TODAY, "09:40");
        manualCheckIn(receptionToken, patientTokenId(ashaToken));
        mockMvc.perform(doctorPost("/api/doctor/queue/call-next", doctorToken)).andExpect(status().isOk());

        // Anonymous doctor list for the display.
        MvcResult doctorsResult = mockMvc.perform(get("/api/kiosk/queue/doctors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].doctorId", notNullValue()))
                .andExpect(jsonPath("$[0].doctorName", notNullValue()))
                .andExpect(jsonPath("$[0].specialization").value("Cardiology"))
                .andExpect(jsonPath("$[0].departmentName").value("Cardiology"))
                .andExpect(jsonPath("$[0].branchName").value("Main Branch"))
                .andExpect(jsonPath("$[0].hospitalName").value("Sunrise Hospital"))
                .andReturn();
        assertThat(readBody(doctorsResult).toString())
                .doesNotContain("Asha", PATIENT1_EMAIL, "patientName", "patientPhone", "patientId");

        // Anonymous live snapshot for today.
        MvcResult snapshotResult = mockMvc.perform(get("/api/kiosk/queue/{doctorId}", doctorId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("QUEUE_UPDATED"))
                .andExpect(jsonPath("$.doctorId").value(doctorId))
                .andExpect(jsonPath("$.doctorName").value("Dr. Vikram Mehta"))
                .andExpect(jsonPath("$.departmentName").value("Cardiology"))
                .andExpect(jsonPath("$.branchName").value("Main Branch"))
                .andExpect(jsonPath("$.hospitalName").value("Sunrise Hospital"))
                .andExpect(jsonPath("$.tokenDate").value("2026-12-21"))
                .andExpect(jsonPath("$.called.tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.called.called").value(true))
                .andExpect(jsonPath("$.queue", hasSize(1)))
                .andExpect(jsonPath("$.queue[0].tokenNumber").value("T-001"))
                .andExpect(jsonPath("$.counts.called").value(1))
                .andExpect(jsonPath("$.counts.checkedIn").value(1))
                .andExpect(jsonPath("$.counts.total").value(1))
                .andExpect(jsonPath("$.lastEvent.eventType").value("TOKEN_CALLED"))
                .andReturn();
        assertThat(readBody(snapshotResult).toString())
                .doesNotContain("Asha", "Rao", PATIENT1_EMAIL, "patientName", "patientPhone", "patientId");

        // Another day has an empty queue.
        mockMvc.perform(get("/api/kiosk/queue/{doctorId}", doctorId).param("date", "2026-12-22"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenDate").value("2026-12-22"))
                .andExpect(jsonPath("$.called", nullValue()))
                .andExpect(jsonPath("$.queue", hasSize(0)))
                .andExpect(jsonPath("$.counts.total").value(0));

        mockMvc.perform(get("/api/kiosk/queue/{doctorId}", 999999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Doctor not found."));
    }
}
