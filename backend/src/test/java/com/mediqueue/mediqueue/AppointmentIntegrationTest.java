package com.mediqueue.mediqueue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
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

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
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
import com.mediqueue.mediqueue.entity.AppointmentStatus;
import com.mediqueue.mediqueue.entity.AuditLog;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.Patient;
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
import com.mediqueue.mediqueue.repository.PatientRepository;
import com.mediqueue.mediqueue.repository.QueueEventRepository;
import com.mediqueue.mediqueue.repository.QueueTokenRepository;
import com.mediqueue.mediqueue.repository.UserRepository;
import com.mediqueue.mediqueue.security.TokenDenylistService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AppointmentIntegrationTest {

    private static final String DOCTOR_PASSWORD = "Doctor123";
    private static final String DOCTOR1_EMAIL = "dr.vikram.mehta@mediqueue.test";
    private static final String DOCTOR2_EMAIL = "dr.test2@mediqueue.test";
    private static final String PATIENT1_EMAIL = "asha.rao@example.com";
    private static final String PATIENT2_EMAIL = "rohan.shah@example.com";
    private static final String RECEPTION_EMAIL = "ravi.reception@mediqueue.test";
    private static final String RECEPTION_PASSWORD = "StaffPass123";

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

    private String adminToken;
    private LocalDate nextMonday;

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
        nextMonday = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));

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
        // Bookings now auto-issue queue tokens; clear them so other integration test
        // classes can truncate doctors, patients and users without FK violations.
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

    /** Creates hospital -> branch -> department and returns {hospitalId, branchId, departmentId}. */
    private long[] createCareChain() throws Exception {
        JsonNode hospital = createHospital("Sunrise Hospital", "SUNRISE");
        JsonNode branch = createBranch(hospital.get("id").asLong(), "Main Branch", "MAIN");
        JsonNode department = createDepartment(branch.get("id").asLong(), "Cardiology", "CARDIO");
        return new long[]{hospital.get("id").asLong(), branch.get("id").asLong(), department.get("id").asLong()};
    }

    private Map<String, Object> bookPayload(long doctorId, long scheduleId, LocalDate date, String startTime,
                                            String reason) {
        Map<String, Object> body = new HashMap<>();
        body.put("doctorId", doctorId);
        body.put("scheduleId", scheduleId);
        body.put("appointmentDate", date.toString());
        body.put("startTime", startTime);
        if (reason != null) {
            body.put("reason", reason);
        }
        return body;
    }

    private JsonNode book(String patientToken, long doctorId, long scheduleId, LocalDate date, String startTime,
                          String reason) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(bookPayload(doctorId, scheduleId, date, startTime, reason))))
                .andExpect(status().isCreated())
                .andReturn();
        return readBody(result);
    }

    private Appointment savePastAppointment(long patientId, long doctorId, long scheduleId, LocalDate date,
                                            String startTime, String endTime, AppointmentStatus status) {
        Patient patient = patientRepository.findById(patientId).orElseThrow();
        Doctor doctor = doctorRepository.findById(doctorId).orElseThrow();
        Appointment appointment = new Appointment();
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setSchedule(doctorScheduleRepository.findById(scheduleId).orElseThrow());
        appointment.setAppointmentDate(date);
        appointment.setStartTime(LocalTime.parse(startTime));
        appointment.setEndTime(LocalTime.parse(endTime));
        appointment.setStatus(status);
        appointment.setReason("Seeded in test");
        return appointmentRepository.saveAndFlush(appointment);
    }

    // ---- tests ----

    @Test
    void patientSearchesSlotsBooksReschedulesAndCancels() throws Exception {
        long[] chain = createCareChain();
        long departmentId = chain[2];
        JsonNode doctor1 = createDoctor(departmentId, "Dr. Vikram Mehta", DOCTOR1_EMAIL);
        long doctor1Id = doctor1.get("id").asLong();
        long scheduleA = createSchedule(doctor1Id, 1, "09:00", "11:00", 20, 3).get("id").asLong();
        long scheduleB = createSchedule(doctor1Id, 1, "11:00", "11:40", 20, 2).get("id").asLong();
        JsonNode doctor2 = createDoctor(departmentId, "Dr. Test Two", DOCTOR2_EMAIL);
        long doctor2Id = doctor2.get("id").asLong();
        createSchedule(doctor2Id, 1, "09:00", "10:00", 20, 2);

        String patientToken = registerPatient("Asha Rao", PATIENT1_EMAIL);
        String otherPatientToken = registerPatient("Rohan Shah", PATIENT2_EMAIL);

        // Slot availability stops at the token limit: 6 slots fit the window, 3 tokens allowed.
        mockMvc.perform(get("/api/catalog/doctors/{doctorId}/slots", doctor1Id)
                        .param("date", nextMonday.toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.doctorName").value("Dr. Vikram Mehta"))
                .andExpect(jsonPath("$.dayName").value("Monday"))
                .andExpect(jsonPath("$.bookable").value(true))
                .andExpect(jsonPath("$.message", nullValue()))
                .andExpect(jsonPath("$.schedules", hasSize(2)))
                .andExpect(jsonPath("$.schedules[0].scheduleId").value(scheduleA))
                .andExpect(jsonPath("$.schedules[0].slotsPerDay").value(6))
                .andExpect(jsonPath("$.schedules[0].maxTokens").value(3))
                .andExpect(jsonPath("$.schedules[0].capacity").value(3))
                .andExpect(jsonPath("$.schedules[0].bookedCount").value(0))
                .andExpect(jsonPath("$.schedules[0].availableCount").value(3))
                .andExpect(jsonPath("$.schedules[0].slots", hasSize(3)))
                .andExpect(jsonPath("$.schedules[0].slots[0].startTime", startsWith("09:00")))
                .andExpect(jsonPath("$.schedules[0].slots[0].endTime", startsWith("09:20")))
                .andExpect(jsonPath("$.schedules[0].slots[0].status").value("AVAILABLE"))
                .andExpect(jsonPath("$.schedules[1].capacity").value(2))
                .andExpect(jsonPath("$.schedules[1].slots", hasSize(2)));

        // Patient books the 09:00 slot.
        JsonNode booked = book(patientToken, doctor1Id, scheduleA, nextMonday, "09:00", "Chest tightness");
        long appointmentId = booked.get("id").asLong();
        assertThat(booked.get("status").asText()).isEqualTo("BOOKED");
        assertThat(booked.get("startTime").asText()).startsWith("09:00");
        assertThat(booked.get("endTime").asText()).startsWith("09:20");
        assertThat(booked.get("scheduleId").asLong()).isEqualTo(scheduleA);
        assertThat(booked.get("patientName").asText()).isEqualTo("Asha Rao");
        assertThat(booked.get("doctorName").asText()).isEqualTo("Dr. Vikram Mehta");
        assertThat(booked.get("doctorSpecialization").asText()).isEqualTo("Cardiology");
        assertThat(booked.get("departmentName").asText()).isEqualTo("Cardiology");
        assertThat(booked.get("branchName").asText()).isEqualTo("Main Branch");
        assertThat(booked.get("hospitalName").asText()).isEqualTo("Sunrise Hospital");
        assertThat(booked.get("reason").asText()).isEqualTo("Chest tightness");
        assertThat(booked.get("cancelledAt").isNull()).isTrue();

        // Slot is now reported as booked.
        mockMvc.perform(get("/api/catalog/doctors/{doctorId}/slots", doctor1Id)
                        .param("date", nextMonday.toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schedules[0].bookedCount").value(1))
                .andExpect(jsonPath("$.schedules[0].availableCount").value(2))
                .andExpect(jsonPath("$.schedules[0].slots[0].status").value("BOOKED"));

        // Another patient cannot take the same slot.
        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherPatientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(bookPayload(doctor1Id, scheduleA, nextMonday, "09:00", null))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("no longer available")));

        // A patient cannot hold two overlapping appointments with different doctors.
        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(bookPayload(doctor2Id,
                                doctorScheduleRepository.findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(doctor2Id)
                                        .get(0).getId(), nextMonday, "09:00", null))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("already has another appointment")));

        // Reschedule the booking to the later schedule of the same doctor.
        mockMvc.perform(patch("/api/patients/me/appointments/{id}/reschedule", appointmentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("scheduleId", scheduleB, "appointmentDate", nextMonday.toString(),
                                "startTime", "11:00"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scheduleId").value(scheduleB))
                .andExpect(jsonPath("$.startTime", startsWith("11:00")))
                .andExpect(jsonPath("$.endTime", startsWith("11:20")))
                .andExpect(jsonPath("$.status").value("BOOKED"));

        // The freed 09:00 slot is available again and the new slot is booked.
        mockMvc.perform(get("/api/catalog/doctors/{doctorId}/slots", doctor1Id)
                        .param("date", nextMonday.toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schedules[0].slots[0].status").value("AVAILABLE"))
                .andExpect(jsonPath("$.schedules[1].slots[0].status").value("BOOKED"));

        // Off-grid reschedule target is rejected.
        mockMvc.perform(patch("/api/patients/me/appointments/{id}/reschedule", appointmentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("scheduleId", scheduleB, "appointmentDate", nextMonday.toString(),
                                "startTime", "11:10"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The selected time is not an available slot for this schedule."));

        // Patient cancels with a reason.
        mockMvc.perform(patch("/api/patients/me/appointments/{id}/cancel", appointmentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("reason", "Recovered"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellationReason").value("Recovered"))
                .andExpect(jsonPath("$.cancelledAt", notNullValue()));

        // Terminal states: no second cancel, no reschedule.
        mockMvc.perform(patch("/api/patients/me/appointments/{id}/cancel", appointmentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Only booked appointments can be cancelled."));

        mockMvc.perform(patch("/api/patients/me/appointments/{id}/reschedule", appointmentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("scheduleId", scheduleA, "appointmentDate", nextMonday.toString(),
                                "startTime", "09:00"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Only booked appointments can be rescheduled."));

        // Patient history scopes.
        mockMvc.perform(get("/api/patients/me/appointments").param("scope", "all")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].status").value("CANCELLED"));

        mockMvc.perform(get("/api/patients/me/appointments").param("scope", "upcoming")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));

        mockMvc.perform(get("/api/patients/me/appointments").param("scope", "past")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));

        // Another patient's appointment cannot be cancelled or rescheduled (404).
        long scheduleDoctor2 = doctorScheduleRepository.findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(doctor2Id)
                .get(0).getId();
        JsonNode otherBooking = book(otherPatientToken, doctor2Id, scheduleDoctor2, nextMonday, "09:00", null);
        long otherAppointmentId = otherBooking.get("id").asLong();
        mockMvc.perform(patch("/api/patients/me/appointments/{id}/cancel", otherAppointmentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Appointment not found."));
    }

    @Test
    void bookingValidationRejectsInvalidSlotsDatesAndInput() throws Exception {
        long[] chain = createCareChain();
        long departmentId = chain[2];
        JsonNode doctor1 = createDoctor(departmentId, "Dr. Vikram Mehta", DOCTOR1_EMAIL);
        long doctor1Id = doctor1.get("id").asLong();
        long scheduleA = createSchedule(doctor1Id, 1, "09:00", "11:00", 20, 3).get("id").asLong();
        JsonNode doctor2 = createDoctor(departmentId, "Dr. Test Two", DOCTOR2_EMAIL);
        long doctor2Id = doctor2.get("id").asLong();
        String patientToken = registerPatient("Asha Rao", PATIENT1_EMAIL);

        // Slot lookup for non-bookable dates still returns 200 with a helpful message.
        mockMvc.perform(get("/api/catalog/doctors/{doctorId}/slots", doctor1Id)
                        .param("date", LocalDate.now().minusDays(1).toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookable").value(false))
                .andExpect(jsonPath("$.message", containsString("past")));

        mockMvc.perform(get("/api/catalog/doctors/{doctorId}/slots", doctor1Id)
                        .param("date", nextMonday.plusDays(1).toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookable").value(false))
                .andExpect(jsonPath("$.schedules", hasSize(0)))
                .andExpect(jsonPath("$.message", containsString("no consultation hours")));

        mockMvc.perform(get("/api/catalog/doctors/{doctorId}/slots", doctor1Id)
                        .param("date", nextMonday.plusDays(61).toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookable").value(false))
                .andExpect(jsonPath("$.message", containsString("60 days")));

        // Missing or malformed parameters.
        mockMvc.perform(get("/api/catalog/doctors/{doctorId}/slots", doctor1Id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/catalog/doctors/{doctorId}/slots", doctor1Id)
                        .param("date", "not-a-date")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isBadRequest());

        // Past date.
        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(bookPayload(doctor1Id, scheduleA, nextMonday.minusWeeks(1), "09:00", null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Appointments cannot be booked for a past date."));

        // Beyond the booking horizon.
        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(bookPayload(doctor1Id, scheduleA, nextMonday.plusDays(61), "09:00", null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("60 days")));

        // Wrong weekday for the schedule.
        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(bookPayload(doctor1Id, scheduleA, nextMonday.plusDays(1), "09:00", null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("runs on Monday")));

        // Off-grid start time.
        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(bookPayload(doctor1Id, scheduleA, nextMonday, "09:10", null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The selected time is not an available slot for this schedule."));

        // Beyond the daily token limit (maxTokens = 3, so 10:00 is the 4th slot).
        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(bookPayload(doctor1Id, scheduleA, nextMonday, "10:00", null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The selected time is not an available slot for this schedule."));

        // Schedule belongs to a different doctor than the one in the request.
        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(bookPayload(doctor2Id, scheduleA, nextMonday, "09:00", null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The selected schedule does not belong to this doctor."));

        // Missing fields produce field errors.
        Map<String, Object> incomplete = new HashMap<>();
        incomplete.put("doctorId", doctor1Id);
        incomplete.put("scheduleId", scheduleA);
        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(incomplete)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.appointmentDate", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.startTime", notNullValue()));

        // Unknown enum / malformed time.
        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("doctorId", doctor1Id, "scheduleId", scheduleA,
                                "appointmentDate", nextMonday.toString(), "startTime", "nine-am"))))
                .andExpect(status().isBadRequest());

        // Unknown scope and unknown doctor.
        mockMvc.perform(get("/api/patients/me/appointments").param("scope", "tomorrow")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Unknown scope. Use upcoming, past or all."));

        mockMvc.perform(get("/api/catalog/doctors/{doctorId}/slots", 99999L)
                        .param("date", nextMonday.toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Doctor not found."));
    }

    @Test
    void doctorAndReceptionManageAppointmentsWithRoleSeparation() throws Exception {
        long[] chain = createCareChain();
        long departmentId = chain[2];
        JsonNode doctor1 = createDoctor(departmentId, "Dr. Vikram Mehta", DOCTOR1_EMAIL);
        long doctor1Id = doctor1.get("id").asLong();
        long scheduleA = createSchedule(doctor1Id, 1, "09:00", "11:00", 20, 3).get("id").asLong();
        long scheduleB = createSchedule(doctor1Id, 1, "11:00", "11:40", 20, 2).get("id").asLong();
        JsonNode doctor2 = createDoctor(departmentId, "Dr. Test Two", DOCTOR2_EMAIL);
        long doctor2Id = doctor2.get("id").asLong();
        long scheduleDoctor2 = createSchedule(doctor2Id, 1, "09:00", "10:00", 20, 2).get("id").asLong();

        String doctor1Token = login(DOCTOR1_EMAIL, DOCTOR_PASSWORD);
        String doctor2Token = login(DOCTOR2_EMAIL, DOCTOR_PASSWORD);
        String receptionToken = seedReceptionistAndLogin();
        String patientToken = registerPatient("Asha Rao", PATIENT1_EMAIL);

        // ---- role separation (RBAC) ----
        mockMvc.perform(get("/api/doctor/appointments").header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reception/appointments").header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/doctor/appointments").header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reception/appointments").header(HttpHeaders.AUTHORIZATION, bearer(doctor1Token)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/doctor/appointments").header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reception/appointments").header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/patients/me/appointments").header(HttpHeaders.AUTHORIZATION, bearer(doctor1Token)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/doctor/appointments"))
                .andExpect(status().isUnauthorized());

        // ---- reception looks up the patient ----
        MvcResult lookup = mockMvc.perform(get("/api/reception/patients").param("query", "asha")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].fullName").value("Asha Rao"))
                .andExpect(jsonPath("$.content[0].email").value(PATIENT1_EMAIL))
                .andReturn();
        long patientId = readBody(lookup).get("content").get(0).get("patientId").asLong();

        mockMvc.perform(get("/api/reception/patients").param("query", "nobody-matches")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));

        // ---- reception books for the patient ----
        Map<String, Object> receptionBooking = new HashMap<>();
        receptionBooking.put("patientId", patientId);
        receptionBooking.put("doctorId", doctor1Id);
        receptionBooking.put("scheduleId", scheduleA);
        receptionBooking.put("appointmentDate", nextMonday.toString());
        receptionBooking.put("startTime", "09:00");
        receptionBooking.put("reason", "Booked at reception");
        MvcResult receptionResult = mockMvc.perform(post("/api/reception/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(receptionBooking)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andExpect(jsonPath("$.patientName").value("Asha Rao"))
                .andExpect(jsonPath("$.reason").value("Booked at reception"))
                .andReturn();
        long appointmentId = readBody(receptionResult).get("id").asLong();

        // ---- doctor lists only their own appointments ----
        mockMvc.perform(get("/api/doctor/appointments").param("scope", "upcoming")
                        .header(HttpHeaders.AUTHORIZATION, bearer(doctor1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(appointmentId))
                .andExpect(jsonPath("$.content[0].doctorId").value(doctor1Id));
        mockMvc.perform(get("/api/doctor/appointments").param("scope", "upcoming")
                        .header(HttpHeaders.AUTHORIZATION, bearer(doctor2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));

        // Future appointments cannot be completed or marked no-show yet.
        mockMvc.perform(patch("/api/doctor/appointments/{id}/status", appointmentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(doctor1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "COMPLETED"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Future appointments cannot be marked as completed or no-show."));

        // Cancel is not accepted through the status endpoint.
        mockMvc.perform(patch("/api/doctor/appointments/{id}/status", appointmentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(doctor1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "CANCELLED"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Status can only be set to COMPLETED or NO_SHOW."));

        // ---- reception filters and reschedules ----
        mockMvc.perform(get("/api/reception/appointments")
                        .param("date", nextMonday.toString())
                        .param("doctorId", String.valueOf(doctor1Id))
                        .param("query", "Asha")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(appointmentId));

        mockMvc.perform(get("/api/reception/appointments").param("query", "nobody-matches")
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));

        mockMvc.perform(patch("/api/reception/appointments/{id}/reschedule", appointmentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("scheduleId", scheduleB, "appointmentDate", nextMonday.toString(),
                                "startTime", "11:20"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scheduleId").value(scheduleB))
                .andExpect(jsonPath("$.startTime", startsWith("11:20")))
                .andExpect(jsonPath("$.endTime", startsWith("11:40")));

        // ---- reception cancels ----
        mockMvc.perform(patch("/api/reception/appointments/{id}/cancel", appointmentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("reason", "Patient requested cancellation"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellationReason").value("Patient requested cancellation"));

        mockMvc.perform(patch("/api/reception/appointments/{id}/cancel", appointmentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Only booked appointments can be cancelled."));

        // ---- past booked appointments: doctor marks completed, reception marks no-show ----
        LocalDate yesterday = LocalDate.now().minusDays(1);
        Appointment past1 = savePastAppointment(patientId, doctor1Id, scheduleA, yesterday,
                "09:00", "09:20", AppointmentStatus.BOOKED);
        Appointment past2 = savePastAppointment(patientId, doctor1Id, scheduleA, yesterday,
                "09:20", "09:40", AppointmentStatus.BOOKED);
        Appointment otherDoctorPast = savePastAppointment(patientId, doctor2Id, scheduleDoctor2, yesterday,
                "09:00", "09:20", AppointmentStatus.BOOKED);

        mockMvc.perform(patch("/api/doctor/appointments/{id}/status", past1.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(doctor1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "COMPLETED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(patch("/api/doctor/appointments/{id}/status", past1.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(doctor1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "NO_SHOW"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Only booked appointments can be marked as completed or no-show."));

        mockMvc.perform(patch("/api/doctor/appointments/{id}/status", otherDoctorPast.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(doctor1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "COMPLETED"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Appointment not found."));

        mockMvc.perform(patch("/api/reception/appointments/{id}/status", past2.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "NO_SHOW"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NO_SHOW"));

        mockMvc.perform(get("/api/doctor/appointments").param("date", yesterday.toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(doctor1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));

        mockMvc.perform(get("/api/doctor/appointments")
                        .param("date", yesterday.toString())
                        .param("status", "NO_SHOW")
                        .header(HttpHeaders.AUTHORIZATION, bearer(doctor1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(past2.getId()));

        // ---- audit trail ----
        List<String> actions = auditLogRepository.findAll().stream().map(AuditLog::getAction).toList();
        assertThat(actions).contains("APPOINTMENT_BOOKED", "APPOINTMENT_RESCHEDULED",
                "APPOINTMENT_CANCELLED", "APPOINTMENT_COMPLETED", "APPOINTMENT_NO_SHOW");
    }

    @Test
    void adminCannotDeleteDoctorOrScheduleThatHasBookings() throws Exception {
        long[] chain = createCareChain();
        long departmentId = chain[2];
        long doctor1Id = createDoctor(departmentId, "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long scheduleA = createSchedule(doctor1Id, 1, "09:00", "11:00", 20, 3).get("id").asLong();
        long doctor2Id = createDoctor(departmentId, "Dr. Test Two", DOCTOR2_EMAIL).get("id").asLong();
        String patientToken = registerPatient("Asha Rao", PATIENT1_EMAIL);

        JsonNode booked = book(patientToken, doctor1Id, scheduleA, nextMonday, "09:00", null);
        long appointmentId = booked.get("id").asLong();

        mockMvc.perform(delete("/api/admin/schedules/{id}", scheduleA)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("booked appointments")));

        mockMvc.perform(delete("/api/admin/doctors/{id}", doctor1Id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("appointment records")));

        // A doctor without appointments can still be removed.
        mockMvc.perform(delete("/api/admin/doctors/{id}", doctor2Id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isNoContent());

        // After cancelling, the schedule can be removed; the history row stays with a null schedule link.
        mockMvc.perform(patch("/api/patients/me/appointments/{id}/cancel", appointmentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/admin/schedules/{id}", scheduleA)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/patients/me/appointments").param("scope", "all")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].scheduleId", nullValue()))
                .andExpect(jsonPath("$.content[0].status").value("CANCELLED"));

        // The doctor still keeps appointment history, so the profile cannot be deleted.
        mockMvc.perform(delete("/api/admin/doctors/{id}", doctor1Id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("appointment records")));
    }

    @Test
    void disabledDoctorOrScheduleStopsAcceptingBookings() throws Exception {
        long[] chain = createCareChain();
        long departmentId = chain[2];
        long doctorId = createDoctor(departmentId, "Dr. Vikram Mehta", DOCTOR1_EMAIL).get("id").asLong();
        long scheduleA = createSchedule(doctorId, 1, "09:00", "11:00", 20, 3).get("id").asLong();
        String patientToken = registerPatient("Asha Rao", PATIENT1_EMAIL);

        // Disable the doctor profile.
        mockMvc.perform(patch("/api/admin/doctors/{id}/enabled", doctorId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("enabled", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        mockMvc.perform(get("/api/catalog/doctors/{doctorId}/slots", doctorId)
                        .param("date", nextMonday.toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(bookPayload(doctorId, scheduleA, nextMonday, "09:00", null))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Doctor not found."));

        // Re-enable the doctor, then disable the schedule itself.
        mockMvc.perform(patch("/api/admin/doctors/{id}/enabled", doctorId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("enabled", true))))
                .andExpect(status().isOk());

        Map<String, Object> disabledSchedule = schedulePayload(1, "09:00", "11:00", 20, 3);
        disabledSchedule.put("enabled", false);
        mockMvc.perform(put("/api/admin/schedules/{id}", scheduleA)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(disabledSchedule)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        mockMvc.perform(get("/api/catalog/doctors/{doctorId}/slots", doctorId)
                        .param("date", nextMonday.toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookable").value(false))
                .andExpect(jsonPath("$.schedules", hasSize(0)))
                .andExpect(jsonPath("$.message", containsString("no consultation hours")));

        mockMvc.perform(post("/api/patients/me/appointments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(bookPayload(doctorId, scheduleA, nextMonday, "09:00", null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("This consultation schedule is not active."));
    }
}
