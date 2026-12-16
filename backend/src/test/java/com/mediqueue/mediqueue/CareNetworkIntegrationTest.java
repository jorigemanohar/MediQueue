package com.mediqueue.mediqueue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.Map;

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
import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.repository.AppointmentRepository;
import com.mediqueue.mediqueue.repository.AuditLogRepository;
import com.mediqueue.mediqueue.repository.BranchRepository;
import com.mediqueue.mediqueue.repository.DepartmentRepository;
import com.mediqueue.mediqueue.repository.DoctorRepository;
import com.mediqueue.mediqueue.repository.DoctorScheduleRepository;
import com.mediqueue.mediqueue.repository.HospitalRepository;
import com.mediqueue.mediqueue.repository.PatientRepository;
import com.mediqueue.mediqueue.repository.UserRepository;
import com.mediqueue.mediqueue.security.TokenDenylistService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CareNetworkIntegrationTest {

    private static final String DOCTOR_PASSWORD = "Doctor123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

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
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private TokenDenylistService tokenDenylistService;

    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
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

        User admin = new User();
        admin.setEmail("admin@mediqueue.test");
        admin.setFullName("Test Admin");
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);
        admin.setPasswordHash(passwordEncoder.encode("AdminPass123"));
        userRepository.saveAndFlush(admin);

        adminToken = login("admin@mediqueue.test", "AdminPass123");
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
        receptionist.setEmail("ravi.reception@mediqueue.test");
        receptionist.setFullName("Ravi Reception");
        receptionist.setRole(Role.RECEPTIONIST);
        receptionist.setEnabled(true);
        receptionist.setPasswordHash(passwordEncoder.encode("StaffPass123"));
        userRepository.saveAndFlush(receptionist);
        return login("ravi.reception@mediqueue.test", "StaffPass123");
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

    private Map<String, Object> doctorPayload(long departmentId, String fullName, String email) {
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
        return body;
    }

    private JsonNode createDoctor(long departmentId, String fullName, String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/doctors")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(doctorPayload(departmentId, fullName, email))))
                .andExpect(status().isCreated())
                .andReturn();
        return readBody(result);
    }

    private Map<String, Object> schedulePayload(int dayOfWeek, String startTime, String endTime,
                                                int slotDuration, int maxTokens) {
        Map<String, Object> body = new HashMap<>();
        body.put("dayOfWeek", dayOfWeek);
        body.put("startTime", startTime);
        body.put("endTime", endTime);
        body.put("slotDurationMinutes", slotDuration);
        body.put("maxTokens", maxTokens);
        return body;
    }

    private JsonNode createSchedule(long doctorId, int dayOfWeek, String startTime, String endTime,
                                    int slotDuration, int maxTokens) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/doctors/{doctorId}/schedules", doctorId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(schedulePayload(dayOfWeek, startTime, endTime, slotDuration, maxTokens))))
                .andExpect(status().isCreated())
                .andReturn();
        return readBody(result);
    }

    /** Creates hospital -> branch -> department -> doctor, returning the doctor JSON. */
    private JsonNode createCareChain() throws Exception {
        JsonNode hospital = createHospital("Sunrise Hospital", "SUNRISE");
        JsonNode branch = createBranch(hospital.get("id").asLong(), "Main Branch", "MAIN");
        JsonNode department = createDepartment(branch.get("id").asLong(), "Cardiology", "CARDIO");
        return createDoctor(department.get("id").asLong(), "Dr. Test One", "dr.test1@example.com");
    }

    // ---- tests ----

    @Test
    void adminBuildsCareNetworkAndPatientBrowsesCatalog() throws Exception {
        JsonNode hospital = createHospital(" Sunrise Hospital ", "sunrise");
        assertThat(hospital.get("code").asText()).isEqualTo("SUNRISE");
        long hospitalId = hospital.get("id").asLong();

        JsonNode branch = createBranch(hospitalId, " Kothrud Branch ", "kothrud");
        assertThat(branch.get("code").asText()).isEqualTo("KOTHRUD");
        assertThat(branch.get("hospitalName").asText()).isEqualTo("Sunrise Hospital");
        long branchId = branch.get("id").asLong();

        JsonNode department = createDepartment(branchId, " Cardiology ", "cardio");
        assertThat(department.get("code").asText()).isEqualTo("CARDIO");
        assertThat(department.get("branchName").asText()).isEqualTo("Kothrud Branch");
        long departmentId = department.get("id").asLong();

        JsonNode doctor = createDoctor(departmentId, " Dr. Test One ", "Dr.Test1@Example.com");
        assertThat(doctor.get("email").asText()).isEqualTo("dr.test1@example.com");
        assertThat(doctor.get("fullName").asText()).isEqualTo("Dr. Test One");
        assertThat(doctor.get("hospitalName").asText()).isEqualTo("Sunrise Hospital");
        assertThat(doctor.get("scheduleCount").asLong()).isZero();
        long doctorId = doctor.get("id").asLong();

        mockMvc.perform(post("/api/admin/doctors/{doctorId}/schedules", doctorId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(schedulePayload(1, "09:00", "13:00", 20, 12))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dayOfWeek").value(1))
                .andExpect(jsonPath("$.dayName").value("Monday"))
                .andExpect(jsonPath("$.startTime", startsWith("09:00")))
                .andExpect(jsonPath("$.endTime", startsWith("13:00")))
                .andExpect(jsonPath("$.slotsPerDay").value(12))
                .andExpect(jsonPath("$.maxTokens").value(12))
                .andExpect(jsonPath("$.enabled").value(true));

        // The doctor can sign in with the created account.
        MvcResult doctorLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", "dr.test1@example.com", "password", DOCTOR_PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("DOCTOR"))
                .andReturn();
        assertThat(readBody(doctorLogin).get("accessToken").asText()).isNotBlank();

        // A patient browses the care network through the catalog.
        String patientToken = registerPatient("Asha Rao", "asha.rao@example.com");

        mockMvc.perform(get("/api/catalog/hospitals").header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].code").value("SUNRISE"))
                .andExpect(jsonPath("$[0].branchCount").value(1));

        mockMvc.perform(get("/api/catalog/hospitals/{id}/branches", hospitalId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].code").value("KOTHRUD"))
                .andExpect(jsonPath("$[0].departmentCount").value(1));

        mockMvc.perform(get("/api/catalog/branches/{id}/departments", branchId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("CARDIO"))
                .andExpect(jsonPath("$[0].doctorCount").value(1));

        mockMvc.perform(get("/api/catalog/departments/{id}/doctors", departmentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].fullName").value("Dr. Test One"))
                .andExpect(jsonPath("$[0].consultationFee").value(750.00))
                .andExpect(jsonPath("$[0].departmentId").value(departmentId));

        mockMvc.perform(get("/api/catalog/doctors/{id}", doctorId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.doctor.fullName").value("Dr. Test One"))
                .andExpect(jsonPath("$.schedules", hasSize(1)))
                .andExpect(jsonPath("$.schedules[0].dayName").value("Monday"))
                .andExpect(jsonPath("$.schedules[0].slotsPerDay").value(12));

        mockMvc.perform(get("/api/admin/audit-logs").param("action", "DOCTOR_CREATED")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].action").value("DOCTOR_CREATED"))
                .andExpect(jsonPath("$.content[0].entityType").value("DOCTOR"));

        mockMvc.perform(get("/api/admin/audit-logs").param("action", "SCHEDULE_CREATED")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].action").value("SCHEDULE_CREATED"));

        mockMvc.perform(get("/api/admin/audit-logs").param("action", "HOSPITAL_CREATED")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].action").value("HOSPITAL_CREATED"));
    }

    @Test
    void catalogRequiresAuthenticationAndAdminRoutesRequireAdminRole() throws Exception {
        mockMvc.perform(get("/api/catalog/hospitals"))
                .andExpect(status().isUnauthorized());

        String patientToken = registerPatient("Asha Rao", "asha.rao@example.com");

        mockMvc.perform(get("/api/admin/hospitals").header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/hospitals")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Nope Hospital", "code", "NOPE"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/doctors").header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isForbidden());

        String receptionistToken = seedReceptionistAndLogin();
        mockMvc.perform(get("/api/catalog/hospitals").header(HttpHeaders.AUTHORIZATION, bearer(receptionistToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(post("/api/admin/doctors")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionistToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(doctorPayload(1L, "Dr. Nope", "dr.nope@example.com"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void validationAndDuplicateRulesForCareNetwork() throws Exception {
        JsonNode hospital = createHospital("Sunrise Hospital", "SUNRISE");
        long hospitalId = hospital.get("id").asLong();

        // Duplicate hospital code -> 409.
        mockMvc.perform(post("/api/admin/hospitals")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Another Sunrise", "code", "sunrise"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("code already exists")));

        // Invalid payload -> 400 with field errors.
        mockMvc.perform(post("/api/admin/hospitals")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", " ", "code", "x"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.code", notNullValue()));

        // Branch codes are unique per hospital, not globally.
        createBranch(hospitalId, "Main Branch", "MAIN");
        mockMvc.perform(post("/api/admin/hospitals/{id}/branches", hospitalId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Duplicate Branch", "code", "main"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("already exists in this hospital")));

        JsonNode secondHospital = createHospital("Riverside Hospital", "RIVERSIDE");
        JsonNode secondBranch = createBranch(secondHospital.get("id").asLong(), "Main Branch", "MAIN");
        assertThat(secondBranch.get("code").asText()).isEqualTo("MAIN");

        JsonNode branch = readBody(mockMvc.perform(get("/api/admin/hospitals/{id}/branches", hospitalId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn()).get(0);
        long branchId = branch.get("id").asLong();

        // Department codes are unique per branch.
        JsonNode department = createDepartment(branchId, "Cardiology", "CARDIO");
        mockMvc.perform(post("/api/admin/branches/{id}/departments", branchId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Duplicate Cardiology", "code", "cardio"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("already exists in this branch")));
        // The same department code is fine in a different branch.
        createDepartment(secondBranch.get("id").asLong(), "Cardiology", "CARDIO");

        // Staff creation endpoint refuses DOCTOR accounts.
        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("fullName", "Dr. Wrong Path", "email", "dr.wrong@mediqueue.test",
                                "password", "Doctor123", "role", "DOCTOR"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Doctors management")));

        long departmentId = department.get("id").asLong();
        createDoctor(departmentId, "Dr. Test One", "dr.test1@example.com");

        // Duplicate doctor email -> 409.
        mockMvc.perform(post("/api/admin/doctors")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(doctorPayload(departmentId, "Dr. Duplicate", "DR.TEST1@example.com"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("already exists")));

        // Unknown department -> 404.
        mockMvc.perform(post("/api/admin/doctors")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(doctorPayload(999_999L, "Dr. Lost", "dr.lost@example.com"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Department not found."));

        // Bean validation on doctor payload -> 400 field errors.
        Map<String, Object> invalidDoctor = doctorPayload(departmentId, "Dr. Invalid", "not-an-email");
        invalidDoctor.put("password", "short");
        invalidDoctor.put("consultationFee", -5);
        invalidDoctor.put("departmentId", null);
        mockMvc.perform(post("/api/admin/doctors")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(invalidDoctor)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.password", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.consultationFee", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.departmentId", notNullValue()));
    }

    @Test
    void scheduleRulesUpdatesAndDeletion() throws Exception {
        JsonNode doctor = createCareChain();
        long doctorId = doctor.get("id").asLong();

        JsonNode mondayMorning = createSchedule(doctorId, 1, "09:00", "13:00", 20, 12);
        long morningId = mondayMorning.get("id").asLong();

        // Overlapping schedule on the same day -> 400.
        mockMvc.perform(post("/api/admin/doctors/{doctorId}/schedules", doctorId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(schedulePayload(1, "12:00", "15:00", 20, 10))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("overlaps an existing schedule on Monday")));

        // End time before start time -> 400.
        mockMvc.perform(post("/api/admin/doctors/{doctorId}/schedules", doctorId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(schedulePayload(2, "10:00", "09:00", 20, 10))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("End time must be after start time")));

        // Window not divisible by slot duration -> 400.
        mockMvc.perform(post("/api/admin/doctors/{doctorId}/schedules", doctorId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(schedulePayload(2, "09:00", "10:00", 25, 10))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("exact multiple")));

        // Invalid day of week -> bean validation 400.
        mockMvc.perform(post("/api/admin/doctors/{doctorId}/schedules", doctorId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(schedulePayload(8, "09:00", "11:00", 20, 10))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.dayOfWeek", notNullValue()));

        // A non-overlapping evening schedule on the same day is accepted.
        JsonNode mondayEvening = createSchedule(doctorId, 1, "16:00", "19:00", 20, 9);
        long eveningId = mondayEvening.get("id").asLong();
        assertThat(mondayEvening.get("slotsPerDay").asInt()).isEqualTo(9);

        // Updating a schedule to overlap another -> 400.
        mockMvc.perform(put("/api/admin/schedules/{id}", morningId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(schedulePayload(1, "09:00", "17:00", 20, 24))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("overlaps")));

        // Updating it to stay non-overlapping (extension of its own window) succeeds.
        mockMvc.perform(put("/api/admin/schedules/{id}", morningId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(schedulePayload(1, "09:00", "15:00", 20, 18))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxTokens").value(18))
                .andExpect(jsonPath("$.slotsPerDay").value(18));

        // The doctor's schedule list reflects both entries ordered by day and time.
        mockMvc.perform(get("/api/admin/doctors/{doctorId}/schedules", doctorId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(morningId))
                .andExpect(jsonPath("$[1].id").value(eveningId));

        // Delete the evening schedule.
        mockMvc.perform(delete("/api/admin/schedules/{id}", eveningId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/admin/doctors/{doctorId}/schedules", doctorId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(delete("/api/admin/schedules/{id}", eveningId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/admin/audit-logs").param("action", "SCHEDULE_DELETED")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].action").value("SCHEDULE_DELETED"));
    }

    @Test
    void disablingCareNetworkNodesHidesThemFromCatalogAndDeleteRemovesDoctor() throws Exception {
        JsonNode doctor = createCareChain();
        long doctorId = doctor.get("id").asLong();
        long doctorUserId = doctor.get("userId").asLong();

        String patientToken = registerPatient("Asha Rao", "asha.rao@example.com");

        JsonNode branch = readBody(mockMvc.perform(get("/api/admin/branches")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn()).get(0);
        long branchId = branch.get("id").asLong();
        JsonNode department = readBody(mockMvc.perform(get("/api/admin/departments")
                        .param("branchId", String.valueOf(branchId))
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn()).get(0);
        JsonNode hospital = readBody(mockMvc.perform(get("/api/admin/hospitals")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn()).get(0);
        long hospitalId = hospital.get("id").asLong();

        // Disable doctor -> login blocked, hidden from catalog, admin still sees it.
        mockMvc.perform(patch("/api/admin/doctors/{id}/enabled", doctorId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("enabled", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.accountEnabled").value(false));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", "dr.test1@example.com", "password", DOCTOR_PASSWORD))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/catalog/departments/{id}/doctors", department.get("id").asLong())
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/catalog/doctors/{id}", doctorId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isNotFound());

        // Re-enable doctor -> visible and can sign in again.
        mockMvc.perform(patch("/api/admin/doctors/{id}/enabled", doctorId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("enabled", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true));
        login("dr.test1@example.com", DOCTOR_PASSWORD);
        mockMvc.perform(get("/api/catalog/doctors/{id}", doctorId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk());

        // Disable department -> hidden from catalog.
        mockMvc.perform(patch("/api/admin/departments/{id}/enabled", department.get("id").asLong())
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("enabled", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));
        mockMvc.perform(get("/api/catalog/branches/{id}/departments", branchId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/catalog/doctors/{id}", doctorId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/admin/departments/{id}/enabled", department.get("id").asLong())
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("enabled", true))))
                .andExpect(status().isOk());

        // Disable branch -> hidden from catalog.
        mockMvc.perform(patch("/api/admin/branches/{id}/enabled", branchId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("enabled", false))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/catalog/hospitals/{id}/branches", hospitalId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(patch("/api/admin/branches/{id}/enabled", branchId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("enabled", true))))
                .andExpect(status().isOk());

        // Disable hospital -> hidden from catalog and its children become unreachable.
        mockMvc.perform(patch("/api/admin/hospitals/{id}/enabled", hospitalId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("enabled", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));
        mockMvc.perform(get("/api/catalog/hospitals").header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/catalog/hospitals/{id}/branches", hospitalId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/admin/hospitals").header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].enabled").value(false));
        mockMvc.perform(patch("/api/admin/hospitals/{id}/enabled", hospitalId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("enabled", true))))
                .andExpect(status().isOk());

        // Delete doctor -> profile, schedules and login account are gone.
        createSchedule(doctorId, 1, "09:00", "13:00", 20, 12);
        mockMvc.perform(delete("/api/admin/doctors/{id}", doctorId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/admin/doctors/{id}", doctorId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isNotFound());
        assertThat(userRepository.existsById(doctorUserId)).isFalse();
        assertThat(doctorScheduleRepository.countByDoctorId(doctorId)).isZero();
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", "dr.test1@example.com", "password", DOCTOR_PASSWORD))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/admin/audit-logs").param("action", "DOCTOR_REMOVED")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].action").value("DOCTOR_REMOVED"));
    }

    @Test
    void doctorListingFiltersAndUpdate() throws Exception {
        JsonNode hospital = createHospital("Sunrise Hospital", "SUNRISE");
        JsonNode branch = createBranch(hospital.get("id").asLong(), "Main Branch", "MAIN");
        long branchId = branch.get("id").asLong();
        JsonNode cardio = createDepartment(branchId, "Cardiology", "CARDIO");
        JsonNode ortho = createDepartment(branchId, "Orthopaedics", "ORTHO");

        JsonNode mehta = createDoctor(cardio.get("id").asLong(), "Dr. Vikram Mehta", "dr.mehta@mediqueue.test");
        createDoctor(ortho.get("id").asLong(), "Dr. Arjun Nair", "dr.nair@mediqueue.test");
        long mehtaId = mehta.get("id").asLong();

        // Department filter.
        mockMvc.perform(get("/api/admin/doctors").param("departmentId", String.valueOf(cardio.get("id").asLong()))
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].fullName").value("Dr. Vikram Mehta"));

        // Query filter on name and specialization.
        mockMvc.perform(get("/api/admin/doctors").param("query", "nair")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].fullName").value("Dr. Arjun Nair"));

        mockMvc.perform(get("/api/admin/doctors").param("query", "cardio")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].fullName", hasItems("Dr. Vikram Mehta", "Dr. Arjun Nair")));

        // Update doctor profile and department.
        Map<String, Object> update = new HashMap<>();
        update.put("fullName", "Dr. Vikram Mehta-Kulkarni");
        update.put("phone", "9876505555");
        update.put("departmentId", ortho.get("id").asLong());
        update.put("specialization", "Interventional Cardiology");
        update.put("qualification", "MBBS, MD, DM");
        update.put("registrationNumber", "REG-2001");
        update.put("experienceYears", 16);
        update.put("consultationFee", 950.50);
        update.put("consultationDurationMinutes", 25);
        update.put("bio", "Updated fictional bio.");
        mockMvc.perform(put("/api/admin/doctors/{id}", mehtaId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Dr. Vikram Mehta-Kulkarni"))
                .andExpect(jsonPath("$.phone").value("9876505555"))
                .andExpect(jsonPath("$.departmentId").value(ortho.get("id").asLong()))
                .andExpect(jsonPath("$.specialization").value("Interventional Cardiology"))
                .andExpect(jsonPath("$.consultationFee").value(950.50))
                .andExpect(jsonPath("$.consultationDurationMinutes").value(25));

        // Audit records capture the update and the department change.
        mockMvc.perform(get("/api/admin/audit-logs").param("action", "DOCTOR_UPDATED")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].action").value("DOCTOR_UPDATED"))
                .andExpect(jsonPath("$.content[0].entityId").value(String.valueOf(mehtaId)));

        // Audit search still finds both care-network actions.
        mockMvc.perform(get("/api/admin/audit-logs").param("action", "DEPARTMENT_CREATED")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].action", hasItem("DEPARTMENT_CREATED")))
                .andExpect(jsonPath("$.content[*].action", not(hasItem("HOSPITAL_CREATED"))));
    }
}
