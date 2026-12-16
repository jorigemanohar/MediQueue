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

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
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

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mediqueue.mediqueue.entity.Appointment;
import com.mediqueue.mediqueue.entity.AuditLog;
import com.mediqueue.mediqueue.entity.Notification;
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

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CaregiverBookingIntegrationTest {

    private static final String DOCTOR_PASSWORD = "Doctor123";
    private static final String DOCTOR1_EMAIL = "dr.vikram.mehta@mediqueue.test";
    private static final String PATIENT1_EMAIL = "asha.rao@example.com";
    private static final String RECEPTION_EMAIL = "ravi.reception@mediqueue.test";
    private static final String STAFF_PASSWORD = "StaffPass123";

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
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private TokenDenylistService tokenDenylistService;

    private String adminToken;
    private String patientToken;
    private LocalDate nextMonday;
    private long doctorId;
    private long scheduleId;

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
        nextMonday = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));

        User admin = new User();
        admin.setEmail("admin@mediqueue.test");
        admin.setFullName("Test Admin");
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);
        admin.setPasswordHash(passwordEncoder.encode("AdminPass123"));
        userRepository.saveAndFlush(admin);
        adminToken = login("admin@mediqueue.test", "AdminPass123");

        JsonNode hospital = createHospital("Sunrise Hospital", "SUNRISE");
        JsonNode branch = createBranch(hospital.get("id").asLong(), "Main Branch", "MAIN");
        JsonNode department = createDepartment(branch.get("id").asLong(), "Cardiology", "CARDIO");
        doctorId = createDoctor(department.get("id").asLong(), "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        scheduleId = createSchedule(doctorId, 1, "09:00", "11:00", 20, 5).get("id").asLong();
        patientToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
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
        receptionist.setPasswordHash(passwordEncoder.encode(STAFF_PASSWORD));
        userRepository.saveAndFlush(receptionist);
        return login(RECEPTION_EMAIL, STAFF_PASSWORD);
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

    private Map<String, Object> bookingBody(String startTime, String reason) {
        Map<String, Object> body = new HashMap<>();
        body.put("doctorId", doctorId);
        body.put("scheduleId", scheduleId);
        body.put("appointmentDate", nextMonday.toString());
        body.put("startTime", startTime);
        if (reason != null) {
            body.put("reason", reason);
        }
        return body;
    }

    private List<AuditLog> auditLogs(String action) {
        return auditLogRepository.findAll().stream()
                .filter(log -> action.equals(log.getAction()))
                .toList();
    }

    // ---- tests ----

    @Test
    void assistedBooking_persistsCaregiverDetailsReturnsThemAndAudits() throws Exception {
        Map<String, Object> body = bookingBody("09:00", "Cardiology review for mother");
        body.put("bookedForSomeoneElse", true);
        body.put("caregiverName", "  Priya Rao  ");
        body.put("caregiverRelationship", "Daughter");
        body.put("caregiverPhone", "+91 98765 43210");

        MvcResult result = mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assistedBooking").value(true))
                .andExpect(jsonPath("$.caregiverName").value("Priya Rao"))
                .andExpect(jsonPath("$.caregiverRelationship").value("Daughter"))
                .andExpect(jsonPath("$.caregiverPhone").value("+91 98765 43210"))
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andReturn();
        long appointmentId = readBody(result).get("id").asLong();

        // Persisted in the appointments table.
        Appointment stored = appointmentRepository.findById(appointmentId).orElseThrow();
        assertThat(stored.isAssistedBooking()).isTrue();
        assertThat(stored.getCaregiverName()).isEqualTo("Priya Rao");
        assertThat(stored.getCaregiverRelationship()).isEqualTo("Daughter");
        assertThat(stored.getCaregiverPhone()).isEqualTo("+91 98765 43210");

        // Returned by the patient appointment listing too.
        MvcResult listResult = mockMvc.perform(get("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(appointmentId))
                .andExpect(jsonPath("$.content[0].assistedBooking").value(true))
                .andExpect(jsonPath("$.content[0].caregiverName").value("Priya Rao"))
                .andExpect(jsonPath("$.content[0].caregiverRelationship").value("Daughter"))
                .andExpect(jsonPath("$.content[0].caregiverPhone").value("+91 98765 43210"))
                .andReturn();
        assertThat(listResult.getResponse().getContentAsString()).contains("Priya Rao");

        // Audit entry records the assistance without storing the caregiver phone number.
        List<AuditLog> bookedLogs = auditLogs("APPOINTMENT_BOOKED");
        assertThat(bookedLogs).hasSize(1);
        AuditLog bookedLog = bookedLogs.get(0);
        assertThat(bookedLog.getEntityId()).isEqualTo(String.valueOf(appointmentId));
        assertThat(bookedLog.getDetails())
                .contains("\"bookedBy\":\"PATIENT\"")
                .contains("\"assistedBooking\":true")
                .contains("\"caregiverName\":\"Priya Rao\"")
                .contains("\"caregiverRelationship\":\"Daughter\"")
                .doesNotContain("98765");

        // Existing booking side effects still fire: queue token issued and notification created.
        assertThat(queueTokenRepository.findByAppointmentIdAndStatusNot(appointmentId,
                com.mediqueue.mediqueue.entity.TokenStatus.CANCELLED)).hasSize(1);
        List<Notification> notifications = notificationRepository.findAll();
        assertThat(notifications).anyMatch(n -> n.getType().name().equals("APPOINTMENT_BOOKED"));
    }

    @Test
    void plainBooking_isNotAssistedAndOmitsCaregiverDetails() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(bookingBody("09:00", "Routine check"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assistedBooking").value(false))
                .andExpect(jsonPath("$.caregiverName", nullValue()))
                .andExpect(jsonPath("$.caregiverRelationship", nullValue()))
                .andExpect(jsonPath("$.caregiverPhone", nullValue()))
                .andReturn();
        long appointmentId = readBody(result).get("id").asLong();

        Appointment stored = appointmentRepository.findById(appointmentId).orElseThrow();
        assertThat(stored.isAssistedBooking()).isFalse();
        assertThat(stored.getCaregiverName()).isNull();

        List<AuditLog> bookedLogs = auditLogs("APPOINTMENT_BOOKED");
        assertThat(bookedLogs).hasSize(1);
        assertThat(bookedLogs.get(0).getDetails())
                .contains("\"assistedBooking\":false")
                .contains("\"bookedBy\":\"PATIENT\"")
                .doesNotContain("caregiverName");
    }

    @Test
    void caregiverDetailsWithoutANameAreRejectedBeforeAnySlotIsTaken() throws Exception {
        // Flag set, but no caregiver name.
        Map<String, Object> flaggedOnly = bookingBody("09:00", null);
        flaggedOnly.put("bookedForSomeoneElse", true);
        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(flaggedOnly)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Caregiver name is required for caregiver-assisted booking."));

        // Relationship without a name.
        Map<String, Object> relationshipOnly = bookingBody("09:00", null);
        relationshipOnly.put("caregiverRelationship", "Spouse");
        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(relationshipOnly)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Caregiver name is required for caregiver-assisted booking."));

        // Phone without a name.
        Map<String, Object> phoneOnly = bookingBody("09:00", null);
        phoneOnly.put("caregiverPhone", "+91 98765 43210");
        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(phoneOnly)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Caregiver name is required for caregiver-assisted booking."));

        // Whitespace-only name counts as missing when assisted booking is requested.
        Map<String, Object> blankName = bookingBody("09:00", null);
        blankName.put("bookedForSomeoneElse", true);
        blankName.put("caregiverName", "   ");
        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(blankName)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Caregiver name is required for caregiver-assisted booking."));

        // None of the rejected attempts created an appointment or a token.
        assertThat(appointmentRepository.count()).isZero();
        assertThat(queueTokenRepository.count()).isZero();

        // A caregiver name alone is enough - relationship and phone stay optional.
        Map<String, Object> nameOnly = bookingBody("09:00", null);
        nameOnly.put("caregiverName", "Suresh Rao");
        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(nameOnly)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assistedBooking").value(true))
                .andExpect(jsonPath("$.caregiverName").value("Suresh Rao"))
                .andExpect(jsonPath("$.caregiverRelationship", nullValue()))
                .andExpect(jsonPath("$.caregiverPhone", nullValue()));
    }

    @Test
    void caregiverFieldLimitsAndPhoneFormatAreValidated() throws Exception {
        Map<String, Object> badPhone = bookingBody("09:00", null);
        badPhone.put("caregiverName", "Priya Rao");
        badPhone.put("caregiverPhone", "call-me-maybe");
        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(badPhone)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.caregiverPhone", notNullValue()));

        Map<String, Object> longName = bookingBody("09:00", null);
        longName.put("caregiverName", "A".repeat(121));
        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(longName)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.caregiverName", notNullValue()));

        Map<String, Object> longRelationship = bookingBody("09:00", null);
        longRelationship.put("caregiverName", "Priya Rao");
        longRelationship.put("caregiverRelationship", "R".repeat(61));
        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(longRelationship)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.caregiverRelationship", notNullValue()));

        assertThat(appointmentRepository.count()).isZero();
    }

    @Test
    void reschedulingAndCancellingKeepTheCaregiverDetails() throws Exception {
        Map<String, Object> body = bookingBody("09:00", "Follow-up");
        body.put("bookedForSomeoneElse", true);
        body.put("caregiverName", "Priya Rao");
        body.put("caregiverRelationship", "Daughter");
        body.put("caregiverPhone", "020-2555 1234");
        MvcResult result = mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isCreated())
                .andReturn();
        long appointmentId = readBody(result).get("id").asLong();

        mockMvc.perform(patch("/api/patients/me/appointments/{id}/reschedule", appointmentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("scheduleId", scheduleId, "appointmentDate", nextMonday.toString(),
                                "startTime", "10:00"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assistedBooking").value(true))
                .andExpect(jsonPath("$.caregiverName").value("Priya Rao"))
                .andExpect(jsonPath("$.caregiverRelationship").value("Daughter"))
                .andExpect(jsonPath("$.caregiverPhone").value("020-2555 1234"))
                .andExpect(jsonPath("$.startTime").value("10:00:00"));

        mockMvc.perform(patch("/api/patients/me/appointments/{id}/cancel", appointmentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("reason", "Rescheduled by caregiver"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.assistedBooking").value(true))
                .andExpect(jsonPath("$.caregiverName").value("Priya Rao"));

        Appointment stored = appointmentRepository.findById(appointmentId).orElseThrow();
        assertThat(stored.isAssistedBooking()).isTrue();
        assertThat(stored.getCaregiverName()).isEqualTo("Priya Rao");
        assertThat(auditLogs("APPOINTMENT_RESCHEDULED")).hasSize(1);
        assertThat(auditLogs("APPOINTMENT_CANCELLED")).hasSize(1);
    }

    @Test
    void receptionBookingsAreNeverMarkedAsCaregiverAssisted() throws Exception {
        String receptionToken = seedReceptionistAndLogin();
        User patientUser = userRepository.findByEmailIgnoreCase(PATIENT1_EMAIL).orElseThrow();
        long patientId = patientRepository.findByUserId(patientUser.getId()).orElseThrow().getId();

        Map<String, Object> body = new HashMap<>();
        body.put("patientId", patientId);
        body.put("doctorId", doctorId);
        body.put("scheduleId", scheduleId);
        body.put("appointmentDate", nextMonday.toString());
        body.put("startTime", "09:00");
        body.put("reason", "Booked at reception desk");
        MvcResult result = mockMvc.perform(post("/api/reception/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assistedBooking").value(false))
                .andExpect(jsonPath("$.caregiverName", nullValue()))
                .andReturn();
        long appointmentId = readBody(result).get("id").asLong();

        Appointment stored = appointmentRepository.findById(appointmentId).orElseThrow();
        assertThat(stored.isAssistedBooking()).isFalse();
        AuditLog bookedLog = auditLogs("APPOINTMENT_BOOKED").get(0);
        assertThat(bookedLog.getDetails())
                .contains("\"bookedBy\":\"RECEPTIONIST\"")
                .contains("\"assistedBooking\":false")
                .doesNotContain("caregiverName");
    }
}
