# MediQueue — Smart Hospital Queue & Appointment Management System

MediQueue is a centralized hospital platform that reduces patient waiting time with online
appointment booking, digital tokens, secure QR check-in, live queue tracking, waiting lists,
laboratory/pharmacy service queues and operational analytics.

> Academic operational prototype. It is **not** a certified clinical or hospital-record system.
> All sample data is fictional.

---

## Phase status

| Phase | Scope | Status |
|-------|-------|--------|
| **1** | Environment & project setup (backend + frontend + PostgreSQL + Redis connectivity) | **Complete** |
| **2** | Authentication & user management (JWT, BCrypt, roles, `users`/`patients`/`audit_logs`, portals) | **Complete** |
| **3** | Hospital, branch, department & doctor management (care network, doctor schedules, Find Care catalog) | **Complete** |
| **4** | Appointment management (slots, booking, reschedule, cancel, doctor & reception workflows) | **Complete** |
| **5** | Digital tokens & QR check-in (auto token issuance, signed QR codes, reception/kiosk/manual/walk-in check-in, reuse protection) | **Complete** |
| **6** | Real-time queue management (STOMP over WebSocket, Redis pub/sub coordination, live doctor/reception/patient/display views) | **Complete** |
| **7** | Notifications (persisted in-app notification centre, event-driven fan-out from appointments/tokens/queue, day-before reminder job, unread badges) | **Complete** |
| **8** | Laboratory & pharmacy service queues (doctor service orders, independent lab/pharmacy counters for service staff, call/recall/skip/start/complete/cancel, patient service tokens, service-queue display, notifications & audit) | **Complete** |
| **9** | Accessibility, analytics & administration (language selection English/हिंदी/मराठी, large-text mode, voice announcements on public displays, caregiver-assisted booking, admin analytics dashboard with branch-wise operational reports, skip link, contrast, reduced motion) | **Complete** |
| **10** | Testing, deployment & documentation (production profile + nginx/systemd/env templates + release script, final UML/architecture diagrams, project report MD + DOCX, 19-slide presentation deck, full regression + live end-to-end pass across all six roles) | **Complete** |

---

## Technology stack

| Layer | Technology |
|-------|------------|
| Frontend | React 19, JavaScript, HTML5, CSS3, React Router 7, Axios, Vite 8 |
| Backend | Java 21, Spring Boot 3.5.16, Spring Security, Spring Data JPA, REST, JWT (jjwt 0.12.6), WebSocket, Actuator, springdoc OpenAPI |
| Database | PostgreSQL 16 (`mediqueue_db`) — authoritative storage |
| Real-time / cache | Redis 5 (cache + queue coordination only; never the system of record) |
| Tools | Maven Wrapper (`mvnw`), Git, Postman, JUnit 5, Mockito |

**Why Spring Boot 3.5.16?** It is the latest 3.5.x maintenance release and has full compatibility
with Java 21, jjwt 0.12.x, ZXing and springdoc 2.8.x. Spring Initializr now defaults to Spring Boot
4.2, which introduces Jackson 3 and Spring Security 7 changes that add risk to an academic timeline.
No stack component was changed — only the Spring Boot version within the same stack.

---

## Development environment (verified)

| Tool | Verified result | Notes |
|------|-----------------|-------|
| Java | OpenJDK 21.0.13.1 LTS (Temurin), `JAVA_HOME` set | Required |
| Maven | Not installed globally | Project ships Maven Wrapper (`backend\mvnw.cmd`) |
| Node.js / npm | v22.20.0 / 10.9.3 | Required for Vite |
| PostgreSQL | 16.16 Windows service `postgresql-x64-16`, port 5432 | `psql.exe` at `C:\Program Files\PostgreSQL\16\bin` (not on PATH) |
| Redis | Not installed globally | Portable Redis 5.0.14.1 placed in `tools\redis\` |
| Git | 2.51.0 | Local repo initialised in `MediQueue\` |

---

## Folder structure (final — after Phase 10)

```text
MediQueue/
├── backend/                                     # Spring Boot 3.5.16 (Java 21, Maven)
│   ├── .mvn/wrapper/  mvnw  mvnw.cmd  pom.xml
│   └── src/
│       ├── main/java/com/mediqueue/mediqueue/
│       │   ├── MediQueueApplication.java
│       │   ├── config/      SecurityConfig, TimeConfig (Clock bean)
│       │   ├── controller/  HealthController, AuthController, PatientController,
│       │   │                AdminUserController, AdminAuditController,
│       │   │                AdminHospitalController, AdminDepartmentController,
│       │   │                AdminDoctorController, CatalogController,
│       │   │                PatientAppointmentController, DoctorAppointmentController,
│       │   │                ReceptionAppointmentController, PatientTokenController,
│       │   │                ReceptionTokenController, KioskController,
│       │   │                DoctorQueueController, ReceptionQueueController,
│       │   │                NotificationController, DoctorServiceOrderController,
│       │   │                ServiceQueueController (/api/lab/** & /api/pharmacy/**),
│       │   │                PatientServiceTokenController, KioskServiceQueueController,
│       │   │                AdminAnalyticsController (/api/admin/analytics)
│       │   ├── service/     HealthService, AuthService, PatientService,
│       │   │                AdminUserService, AuditService, HospitalService,
│       │   │                DepartmentService, DoctorService, CatalogService,
│       │   │                AppointmentService, TokenService, CheckInService, QrCodeService,
│       │   │                QueueService, QueueBroadcastService, NotificationService,
│       │   │                NotificationReminderJob, ServiceQueueService,
│       │   │                ServiceQueueBroadcastService, AnalyticsService
│       │   ├── repository/  UserRepository, UserSpecifications, PatientRepository,
│       │   │                PatientSpecifications, AuditLogRepository, HospitalRepository,
│       │   │                BranchRepository, DepartmentRepository, DoctorRepository,
│       │   │                DoctorSpecifications, DoctorScheduleRepository,
│       │   │                AppointmentRepository, AppointmentSpecifications,
│       │   │                QueueTokenRepository, QueueTokenSpecifications, CheckInRepository,
│       │   │                QueueEventRepository, NotificationRepository,
│       │   │                ServiceQueueRepository, ServiceTokenRepository
│       │   ├── entity/      User, Patient, AuditLog, Role, Gender, Hospital, Branch,
│       │   │                Department, Doctor, DoctorSchedule, Appointment, AppointmentStatus,
│       │   │                QueueToken, TokenSource, TokenStatus, CheckIn, CheckInMethod,
│       │   │                QueueEvent, QueueEventType, Notification, NotificationType,
│       │   │                ServiceType, ServiceTokenStatus, ServiceQueue, ServiceToken
│       │   ├── dto/         Register/Login/Auth/User/Patient/Audit/Error DTO records,
│       │   │                Hospital/Branch/Department/Doctor/Schedule/Catalog DTO records,
│       │   │                AppointmentBook/ReceptionAppointment/Reschedule/Cancel/
│       │   │                StatusUpdate/AppointmentResponse/DoctorSlots/ScheduleSlots/
│       │   │                SlotOption/PatientLookup DTO records,
│       │   │                Token/QrCheckIn/WalkInToken/CheckInResponse/CheckInSummary/
│       │   │                KioskCheckInResponse DTO records,
│       │   │                QueueSnapshot/QueueBoardItem/QueueLastEvent/QueueEntryView/
│       │   │                QueueEventView/DoctorQueueView/ReceptionQueueBoardResponse/
│       │   │                PatientQueueView/SkipQueueTokenRequest/KioskQueueDoctorResponse
│       │   │                / NotificationResponse/UnreadCountResponse/
│       │   │                MarkAllNotificationsReadResponse DTO records,
│       │   │                ServiceOrderRequest/ServiceQueueOptionResponse/
│       │   │                ServiceOrderPatientOption/ServiceOrderContextResponse/
│       │   │                ServiceTokenEntryView/PatientServiceTokenView/ServiceQueueSummary/
│       │   │                ServiceQueueBoardResponse/ServiceQueueView/ServiceBoardItem/
│       │   │                ServiceQueueSnapshot/CancelServiceTokenRequest DTO records,
│       │   │                AnalyticsOverviewResponse/AnalyticsDailyPoint/AnalyticsDepartmentCount/
│       │   │                AnalyticsDoctorWorkload/AnalyticsHourlyCount/AnalyticsBranchReport/
│       │   │                AnalyticsServiceQueueVolume DTO records
│       │   ├── security/    JwtService, JwtAuthenticationFilter, UserPrincipal,
│       │   │                MediQueueUserDetailsService, TokenDenylistService,
│       │   │                ClientIpResolver, RestAuthenticationEntryPoint, RestAccessDeniedHandler
│       │   ├── exception/   GlobalExceptionHandler + domain exceptions (incl. ConflictException → 409)
│       │   └── websocket/   WebSocketConfig, StompAuthChannelInterceptor, QueueRedisConfig
│       ├── main/resources/application.properties, application-prod.properties (prod profile)
│       └── test/
│           ├── resources/application-test.properties   # H2 in PostgreSQL mode
│           └── java/com/mediqueue/mediqueue/
│               ├── AuthAndUserIntegrationTest, CareNetworkIntegrationTest,
│               │   AppointmentIntegrationTest, TokenAndCheckInIntegrationTest,
│               │   QueueIntegrationTest, NotificationIntegrationTest,
│               │   ServiceQueueIntegrationTest, AnalyticsIntegrationTest,
│               │   CaregiverBookingIntegrationTest,
│               │   controller/, security/, service/, websocket/, repository/
├── frontend/                                    # React 19 + Vite 8 + @stomp/stompjs (no chart library)
│   ├── index.html  package.json  vite.config.js  .env.example
│   └── src/
│       ├── main.jsx  App.jsx  index.css
│       ├── i18n/        translations (English / हिंदी / मराठी dictionaries + translate helper)
│       ├── components/  BrandMark, Alert, ProtectedRoute, SystemStatusCard, SlotPicker,
│       │                LiveBadge, QueueSnapshotBoard, ServiceSnapshotBoard,
│       │                SkipLink, AccessibilityControls (language, large text, voice)
│       ├── hooks/       useQueueLive (STOMP subscription lifecycle),
│       │                useServiceQueueLive (service-queue STOMP subscription),
│       │                useUnreadNotifications (badge polling + change events),
│       │                useVoiceAnnouncement (Web Speech API announcements)
│       ├── layouts/     AppLayout (sidebar + topbar + notification badge + accessibility toolbar)
│       ├── context/     AuthContext, PreferencesContext (language, large text, voice)
│       ├── services/    api, authService, patientService, adminService, healthService,
│       │                careAdminService, catalogService, appointmentService, tokenService,
│       │                queueService (REST), queueSocket (STOMP client), notificationService,
│       │                serviceQueueService (service-queue REST)
│       ├── utils/       session, roleHome, apiError, format, appointmentDisplay, tokenDisplay,
│       │                queueDisplay, serviceQueueDisplay
│       └── pages/
│           ├── LandingPage, LoginPage, RegisterPage, ForbiddenPage, NotFoundPage,
│           │   PortalPlaceholderPage (redirects to roleHome),
│           │   KioskPage (public self-service kiosk),
│           │   QueueDisplayPage (public waiting-room live display),
│           │   ServiceQueueDisplayPage (public lab & pharmacy live display),
│           │   NotificationsPage (notification centre for every signed-in role)
│           ├── patient/  PatientDashboardPage, PatientProfilePage, FindCarePage
│           │             (caregiver-assisted booking), PatientAppointmentsPage,
│           │             PatientTokensPage (live queue panel),
│           │             PatientServiceTokensPage (lab & pharmacy tokens + position)
│           ├── admin/    AdminUsersPage, AdminAuditPage, AdminHospitalsPage,
│           │             AdminDepartmentsPage, AdminDoctorsPage,
│           │             AdminAnalyticsPage (KPI dashboard + inline CSS charts + range filter)
│           ├── doctor/   DoctorAppointmentsPage, DoctorQueuePage (live queue console),
│           │             DoctorServiceOrdersPage (raise lab/pharmacy orders)
│           ├── reception/ ReceptionAppointmentsPage, ReceptionCheckInPage,
│           │             ReceptionQueuePage (live queues board)
│           └── services/  ServiceQueueConsolePage (shared lab / pharmacy counter console)
├── database/
│   ├── setup-database.ps1                       # Creates/updates role + database (idempotent)
│   ├── schema.sql                               # Authoritative schema: all Phase 1-9 tables
│   └── sample-data.sql                          # Fictional demo accounts, care network, 2 appointments, 2 tokens, 1 check-in, 6 service queues
├── docs/
│   ├── api-documentation/auth-and-users.md      # Phase 2 API reference
│   ├── api-documentation/care-network.md        # Phase 3 API reference
│   ├── api-documentation/appointments.md        # Phase 4 API reference
│   ├── api-documentation/tokens-and-checkin.md  # Phase 5 API reference
│   ├── api-documentation/realtime-queue.md      # Phase 6 API + WebSocket reference
│   ├── api-documentation/notifications.md       # Phase 7 API reference
│   ├── api-documentation/service-queues.md      # Phase 8 API + WebSocket reference
│   ├── api-documentation/analytics-and-administration.md  # Phase 9 analytics + caregiver booking + accessibility notes
│   ├── architecture/README.md                   # Final architecture & UML reference (diagrams, data model, flows, security, accessibility)
│   ├── deployment.md                            # Production deployment guide (build, DB, env, nginx/TLS, systemd, backups, checklist)
│   ├── diagrams/                                # 7 diagrams as SVG (source) + PNG (1.5x raster): system, modules, ER, use case, 2 sequences, deployment
│   ├── report/MediQueue-Project-Report.md       # Final project report (Markdown source)
│   ├── report/MediQueue-Project-Report.docx     # Final project report (43 pages, TOC, 29 tables, 7 diagrams)
│   └── presentation/MediQueue-Presentation.pptx # Final presentation deck (19 slides, editable native bar chart)
├── deploy/
│   ├── mediqueue-backend.env.example            # Environment template for prod (no real secrets)
│   ├── nginx/mediqueue.conf                     # TLS reverse proxy, SPA fallback, /api and /ws proxy
│   └── systemd/mediqueue-backend.service        # systemd unit running the jar with prod profile
├── scripts/
│   ├── build-release.ps1                        # Builds backend jar + frontend dist into release/
│   └── e2e-smoke.mjs                            # Live end-to-end pass: REST + anonymous STOMP, 79 checks, six roles
├── tools/redis/                                 # Portable Redis (git-ignored)
├── .gitignore
└── README.md
```

---

## Phase 1 — Objectives and what was built

1. Verified the development environment (Java 21, Node 22, PostgreSQL 16.16, portable Redis 5).
2. Created the `MediQueue` skeleton (`frontend`, `backend`, `database`, `docs`) and Maven Wrapper.
3. Provisioned PostgreSQL database `mediqueue_db` and application role `mediqueue`.
4. Configured Spring Boot with environment-driven datasource, JPA (`ddl-auto=validate`),
   stateless Security, CORS and actuator health.
5. Added `GET /api/health` probing PostgreSQL and Redis, plus the React landing page with a live
   **System connectivity** card.

---

## Phase 2 — Authentication & user management (complete)

**Objectives**

1. Authoritative SQL schema for accounts: `users`, `patients`, `audit_logs`.
2. Registration (patient self-service), login, current-user endpoint and logout with **BCrypt**
   password hashing and **JWT (HS256)** access tokens.
3. Server-enforced role-based access control for `PATIENT`, `DOCTOR`, `RECEPTIONIST`, `ADMIN`,
   `LAB_STAFF`, `PHARMACY_STAFF`.
4. Token revocation on logout via a Redis denylist (`auth:denylist:<jti>`, TTL = token expiry).
   PostgreSQL stays the system of record; if Redis is unavailable the denylist fails open with a
   logged warning so logins never break.
5. Audit trail (`audit_logs`) for registrations, logins (success/failure), logouts, profile
   updates, password changes and administrator actions.
6. Patient profile management (personal details + emergency contact) and password change.
7. Administrator user management: list/search/filter accounts, create staff accounts, enable or
   disable accounts with guard rails (cannot disable yourself, cannot disable the last active admin).
8. React portals wired to the API: login, register, patient dashboard/profile, admin users and
   audit-trail pages, role-guarded routes, session persistence and automatic sign-out on 401.
9. Automated tests: unit (services, JWT), repository (`@DataJpaTest`) and full MockMvc integration
   tests on H2.

**Database changes (`database/schema.sql`, applied to `mediqueue_db`)**

| Table | Key columns & constraints |
|-------|--------------------------|
| `users` | `id`, `email` (unique, lowercase format check), `password_hash` (BCrypt), `full_name`, `phone`, `role` (CHECK on 6 roles), `enabled`, `last_login_at`, timestamps; index on `role` |
| `patients` | `id`, `user_id` (unique FK → `users`, ON DELETE CASCADE), `date_of_birth`, `gender` (CHECK), `blood_group` (CHECK), `address`, `emergency_contact_name`, `emergency_contact_phone`, timestamps |
| `audit_logs` | `id`, `user_id` (FK → `users`, ON DELETE SET NULL), `action`, `entity_type`, `entity_id`, `details` (JSON text), `ip_address`, `created_at`; indexes on `user_id`, `action`, `created_at DESC` |

Apply schema and sample data (PowerShell, from the `MediQueue` folder):

```powershell
$env:PGPASSWORD = "MediQueue@2026"
$psql = "C:\Program Files\PostgreSQL\16\bin\psql.exe"
& $psql -U mediqueue -h 127.0.0.1 -d mediqueue_db -v ON_ERROR_STOP=1 -f .\database\schema.sql
& $psql -U mediqueue -h 127.0.0.1 -d mediqueue_db -v ON_ERROR_STOP=1 -f .\database\sample-data.sql
Remove-Item Env:PGPASSWORD
```

Both scripts are idempotent. `schema.sql` is the source of truth — Hibernate runs with
`ddl-auto=validate` and never alters tables.

**Fictional demo accounts (`database/sample-data.sql`, local development only)**

| Role | Email | Password |
|------|-------|----------|
| Administrator | `admin@mediqueue.test` | `Admin@1234` |
| Receptionist | `ravi.reception@mediqueue.test` | `Staff@1234` |
| Laboratory Staff | `neha.lab@mediqueue.test` | `Staff@1234` |
| Pharmacy Staff | `arjun.pharmacy@mediqueue.test` | `Staff@1234` |
| Patient | `asha.rao@example.com` | `Patient@1234` |

Additional receptionists, lab/pharmacy staff and administrators are created from **Users & Access**.
Doctor accounts are created from **Doctors & Schedules** so the login account and clinical profile
are created together (Phase 3).

**REST API summary** (full request/response reference: `docs/api-documentation/auth-and-users.md`)

| Method | Path | Access | Purpose |
|--------|------|--------|---------|
| POST | `/api/auth/register` | Public | Register a patient account and receive a JWT (201) |
| POST | `/api/auth/login` | Public | Authenticate and receive a JWT |
| GET | `/api/auth/me` | Any signed-in user | Current account details |
| POST | `/api/auth/logout` | Any signed-in user | Revoke the current token (Redis denylist) |
| GET | `/api/patients/me` | `PATIENT` | Patient profile |
| PUT | `/api/patients/me` | `PATIENT` | Update profile and emergency contact |
| PUT | `/api/patients/me/password` | `PATIENT` | Change password (verifies current password) |
| GET | `/api/admin/users` | `ADMIN` | Paginated accounts; filters `role`, `query` |
| POST | `/api/admin/users` | `ADMIN` | Create a staff account (non-patient roles only) |
| PATCH | `/api/admin/users/{id}/enabled` | `ADMIN` | Enable/disable an account |
| GET | `/api/admin/audit-logs` | `ADMIN` | Paginated audit trail; optional `action` filter |

All errors share one JSON shape: `{ timestamp, status, error, message, fieldErrors, path }`.

**Validation rules enforced by the backend**

- Registration/login: valid email, password 8–72 characters with at least one letter and one digit.
- Profile: optional phone pattern (`7–20` digits, `+ ( ) - space` allowed), date of birth in the past,
  blood group `A±, B±, AB±, O±`, gender `MALE/FEMALE/OTHER`, address ≤ 500 chars.
- Staff creation: only staff roles; duplicate emails are rejected with `409 Conflict` (case-insensitive).

---

## Phase 3 — Hospital, branch, department & doctor management (complete)

**Objectives**

1. Model the care network: `hospitals` → `branches` → `departments` → `doctors` → `doctor_schedules`.
2. Admin CRUD for hospitals and branches (list, create, update, enable/disable).
3. Admin CRUD for departments scoped to a branch (list, create, update, enable/disable).
4. Doctor management: add a doctor (login account + clinical profile created atomically), update
   profile/department, enable/disable (toggles login access and catalog visibility), remove
   (deletes schedules, detaches audit references, deletes the login account), search by name/email/
   specialization, filter by department, paginate.
5. Weekly doctor schedules: day of week, time window, slot duration, slots per day (derived),
   daily token limit; validation for end > start, exact slot multiples, max 200 slots/day and
   no overlap on the same doctor + day.
6. Read-only patient **catalog** (`/api/catalog/**`): browse enabled hospitals → branches →
   departments → doctors and view a doctor's fee, duration, experience and weekly schedule.
   Disabling any node in the chain hides everything beneath it.
7. Doctor accounts can no longer be created from `/api/admin/users` (400 with guidance) so a
   doctor can never exist without a clinical profile.
8. React UI: **Hospitals & Branches**, **Departments**, **Doctors & Schedules** admin pages and the
   patient **Find Care** page, all wired to the live API with validation, alerts and empty states.
9. Automated tests: unit tests for the three new services, doctor specification repository tests
   on H2, and a full MockMvc care-network integration test.

**Database changes (`database/schema.sql`, applied to `mediqueue_db`)**

| Table | Key columns & constraints |
|-------|--------------------------|
| `hospitals` | `id`, `name`, `code` (unique, uppercase `^[A-Z0-9-]{2,20}$`), `description`, `address`, `city`, `state`, `phone`, `email`, `enabled`, timestamps |
| `branches` | `id`, `hospital_id` (FK → `hospitals`, ON DELETE CASCADE), `name`, `code`, `address`, `city`, `state`, `phone`, `email`, `enabled`, timestamps; unique `(hospital_id, code)` |
| `departments` | `id`, `branch_id` (FK → `branches`, ON DELETE CASCADE), `name`, `code`, `description`, `enabled`, timestamps; unique `(branch_id, code)` |
| `doctors` | `id`, `user_id` (unique FK → `users`, ON DELETE CASCADE), `department_id` (FK → `departments`, ON DELETE RESTRICT), `specialization`, `qualification`, `registration_number`, `experience_years` (0–70), `consultation_fee` (≥ 0), `consultation_duration_minutes` (5–120), `bio`, `enabled`, timestamps |
| `doctor_schedules` | `id`, `doctor_id` (FK → `doctors`, ON DELETE CASCADE), `day_of_week` (1–7), `start_time`, `end_time` (`end_time > start_time`), `slot_duration_minutes` (5–120), `max_tokens` (1–200), `enabled`, timestamps; unique `(doctor_id, day_of_week, start_time)` |

Apply schema and sample data (PowerShell, from the `MediQueue` folder):

```powershell
$env:PGPASSWORD = "MediQueue@2026"
$psql = "C:\Program Files\PostgreSQL\16\bin\psql.exe"
& $psql -U mediqueue -h 127.0.0.1 -d mediqueue_db -v ON_ERROR_STOP=1 -f .\database\schema.sql
& $psql -U mediqueue -h 127.0.0.1 -d mediqueue_db -v ON_ERROR_STOP=1 -f .\database\sample-data.sql
Remove-Item Env:PGPASSWORD
```

Seeded Phase 3 data (fictional): 2 hospitals (SUNRISE — Pune, RIVERSIDE — Nashik), 3 branches
(KOTHRUD, HINJEWADI, MAIN), 7 departments, 5 doctors (password `Doctor@1234` for all) and
30 weekly schedules.

| Doctor | Email | Department | Fee / Duration |
|--------|-------|------------|----------------|
| Dr. Vikram Mehta | `dr.vikram.mehta@mediqueue.test` | Cardiology, Kothrud | ₹800 / 20 min |
| Dr. Sneha Iyer | `dr.sneha.iyer@mediqueue.test` | General Medicine, Kothrud | ₹600 / 15 min |
| Dr. Arjun Nair | `dr.arjun.nair@mediqueue.test` | Orthopaedics, Kothrud | ₹700 / 15 min |
| Dr. Kavita Deshmukh | `dr.kavita.deshmukh@mediqueue.test` | Paediatrics, Hinjewadi | ₹550 / 15 min |
| Dr. Rohan Kulkarni | `dr.rohan.kulkarni@mediqueue.test` | General Medicine, Nashik Main | ₹500 / 15 min |

**REST API summary** (full reference: `docs/api-documentation/care-network.md`)

| Method | Path | Access | Purpose |
|--------|------|--------|---------|
| GET / POST | `/api/admin/hospitals` | `ADMIN` | List / create hospitals |
| PUT / PATCH | `/api/admin/hospitals/{id}` / `/enabled` | `ADMIN` | Update / enable-disable hospital |
| GET | `/api/admin/branches` | `ADMIN` | All branches with hospital names |
| GET / POST | `/api/admin/hospitals/{hospitalId}/branches` | `ADMIN` | List / create branches |
| PUT / PATCH | `/api/admin/branches/{id}` / `/enabled` | `ADMIN` | Update / enable-disable branch |
| GET | `/api/admin/departments?branchId=` | `ADMIN` | Departments of a branch |
| POST | `/api/admin/branches/{branchId}/departments` | `ADMIN` | Create department |
| PUT / PATCH | `/api/admin/departments/{id}` / `/enabled` | `ADMIN` | Update / enable-disable department |
| GET | `/api/admin/doctors?departmentId=&query=&page=&size=` | `ADMIN` | Paginated doctor list |
| GET / POST | `/api/admin/doctors` , `/api/admin/doctors/{id}` | `ADMIN` | Read / create doctor (account + profile) |
| PUT / PATCH / DELETE | `/api/admin/doctors/{id}` , `/enabled` | `ADMIN` | Update / enable-disable / remove doctor |
| GET / POST | `/api/admin/doctors/{doctorId}/schedules` | `ADMIN` | List / add schedule slot |
| PUT / DELETE | `/api/admin/schedules/{id}` | `ADMIN` | Update / delete schedule slot |
| GET | `/api/catalog/hospitals` → `/branches` → `/departments` → `/doctors` | Any signed-in user | Enabled care network catalog |
| GET | `/api/catalog/doctors/{doctorId}` | Any signed-in user | Doctor detail + enabled schedules |

**Validation rules enforced by the backend**

- Codes (hospital, branch, department): 2–20 chars `[A-Za-z0-9-]`, stored uppercase, unique in scope.
- Doctor: email unique; password 8–72 chars with letter + digit; experience 0–70; fee ≥ 0 (≤ 2
  decimals); duration 5–120 minutes; department must exist.
- Schedule: day 1–7; end > start; window ≥ one slot and an exact multiple of slot duration;
  ≤ 200 slots per day; no overlap with the same doctor's other schedules on that day.

---

## Phase 4 — Appointment management (complete)

**Objectives**

1. Authoritative `appointments` table with a partial unique index that makes double-booking the
   same doctor/date/slot impossible at database level even under concurrent requests.
2. Slot engine (`AppointmentService.getDoctorSlots`): derive bookable slots from the doctor's
   enabled weekly schedules for a date — `[windowStart, windowEnd)` on the schedule's slot-duration
   grid, capacity = `min(slotsPerDay, maxTokens)`, each slot reported as `AVAILABLE`, `BOOKED` or
   `PAST`; 60-day booking horizon; respects the enabled hospital → branch → department → doctor →
   schedule chain.
3. Patient booking from **Find Care**: pick a date, choose an available slot from the live grid,
   add an optional reason, book. **My Appointments** page lists upcoming / past / all visits with
   pagination, cancel (future booked visits, optional reason, slot freed immediately) and
   reschedule to another available slot.
4. Doctor portal: **My Appointments** with date/status filters and upcoming/past/all scope; mark a
   booked visit `COMPLETED` or `NO_SHOW` only on the appointment day or later (two-step inline
   confirmation); doctors can only see and update their own appointments (others → 404).
5. Reception portal: lookup patients (name/email/phone), book an appointment on a patient's
   behalf through the same hospital → branch → department → doctor → slot cascade, and work a
   filtered appointment list (patient, doctor, date, status, text query, scope). Reception can
   cancel any booked visit (including past ones), reschedule today-or-future visits, and mark
   completed/no-show for today or earlier.
6. Conflict and consistency rules: schedule must belong to the chosen doctor and be active; exact
   slot-grid match; date must match the schedule weekday; no doctor double-booking; no overlapping
   appointment for the same patient; slot taken → `409 Conflict`; past date/slot and horizon
   limits → `400`.
7. Audit trail: `APPOINTMENT_BOOKED`, `APPOINTMENT_RESCHEDULED`, `APPOINTMENT_CANCELLED`,
   `APPOINTMENT_COMPLETED`, `APPOINTMENT_NO_SHOW` with actor, entity and JSON details; added to the
   Admin Audit Trail quick-action filter.
8. Automated tests: 41 unit tests for `AppointmentService`, 5 MockMvc integration tests on H2
   (`AppointmentIntegrationTest`).

**Database changes (`database/schema.sql`, applied to `mediqueue_db`)**

| Table | Key columns & constraints |
|-------|--------------------------|
| `appointments` | `id`, `patient_id` (FK → `patients`, ON DELETE RESTRICT), `doctor_id` (FK → `doctors`, ON DELETE RESTRICT), `schedule_id` (FK → `doctor_schedules`, ON DELETE SET NULL), `appointment_date`, `start_time`, `end_time`, `status` (CHECK `BOOKED/COMPLETED/CANCELLED/NO_SHOW`), `reason`, `cancellation_reason`, `cancelled_at`, timestamps; CHECK `end_time > start_time`; indexes on `(patient_id)`, `(doctor_id, appointment_date)`, `(appointment_date)`; **partial unique index** `uq_appointments_active_slot (doctor_id, appointment_date, start_time) WHERE status = 'BOOKED'` |

Apply schema and sample data (PowerShell, from the `MediQueue` folder):

```powershell
$env:PGPASSWORD = "MediQueue@2026"
$psql = "C:\Program Files\PostgreSQL\16\bin\psql.exe"
& $psql -U mediqueue -h 127.0.0.1 -d mediqueue_db -v ON_ERROR_STOP=1 -f .\database\schema.sql
& $psql -U mediqueue -h 127.0.0.1 -d mediqueue_db -v ON_ERROR_STOP=1 -f .\database\sample-data.sql
Remove-Item Env:PGPASSWORD
```

Seeded Phase 4 data (fictional, relative to the current week so the demo always has history and an
upcoming visit): Asha Rao with Dr. Vikram Mehta — one `COMPLETED` visit (last Monday 09:00, reason
"Routine cardiac follow-up") and one `BOOKED` visit (next Monday 09:00, reason "Cardiology
consultation"). The script is idempotent (rows matched by patient + reason).

**REST API summary** (full request/response reference: `docs/api-documentation/appointments.md`)

| Method | Path | Access | Purpose |
|--------|------|--------|---------|
| GET | `/api/catalog/doctors/{doctorId}/slots?date=YYYY-MM-DD` | Any signed-in user | Slot grid: per schedule window, capacity, booked/available counts, slot statuses |
| GET | `/api/patients/me/appointments?scope=&page=&size=` | `PATIENT` | Own appointments (`upcoming` / `past` / `all`) |
| POST | `/api/patients/me/appointments` | `PATIENT` | Book a slot (201) |
| PATCH | `/api/patients/me/appointments/{id}/cancel` | `PATIENT` | Cancel a future booked appointment (optional `reason`) |
| PATCH | `/api/patients/me/appointments/{id}/reschedule` | `PATIENT` | Move a future booked appointment to another available slot |
| GET | `/api/doctor/appointments?date=&status=&scope=&page=&size=` | `DOCTOR` | Own appointments with filters |
| PATCH | `/api/doctor/appointments/{id}/status` | `DOCTOR` | Mark `COMPLETED` or `NO_SHOW` (today or later) |
| GET | `/api/reception/patients?query=&page=&size=` | `RECEPTIONIST` | Patient lookup for booking |
| GET | `/api/reception/appointments?patientId=&doctorId=&date=&status=&query=&scope=&page=&size=` | `RECEPTIONIST` | Filtered appointment list |
| POST | `/api/reception/appointments` | `RECEPTIONIST` | Book for a patient (201) |
| PATCH | `/api/reception/appointments/{id}/cancel` | `RECEPTIONIST` | Cancel any booked appointment |
| PATCH | `/api/reception/appointments/{id}/reschedule` | `RECEPTIONIST` | Move a booked today-or-future appointment |
| PATCH | `/api/reception/appointments/{id}/status` | `RECEPTIONIST` | Mark `COMPLETED` or `NO_SHOW` (today or earlier) |

**Validation rules enforced by the backend**

- Schedule belongs to the doctor and is active; doctor, department, branch and hospital enabled;
  patient account enabled.
- `appointmentDate` from today to `today + 60 days`; weekday must match the schedule `dayOfWeek`;
  `startTime` must be exactly on the schedule's slot grid.
- Slot already booked → `409 This slot is no longer available. Please choose another slot.`;
  overlap with the same doctor's other appointment → `400`; overlap with the patient's own other
  appointment → `409 The patient already has another appointment during this time.`
- Cancel: only `BOOKED`; patient only today-or-future (past → `400`, contact reception);
  reception may cancel past booked visits.
- Reschedule: only `BOOKED` today-or-future; cannot move to the same slot, a taken slot, or a time
  overlapping the patient's own other appointment.
- Status: only `COMPLETED` or `NO_SHOW`, only from `BOOKED`, only for today or earlier (future →
  `400 Future appointments cannot be marked as completed or no-show.`).
- Unknown or foreign appointment id → `404 Appointment not found.`

---

## Phase 5 — Digital tokens & QR check-in (complete)

**Objectives**

1. **Automatic token issuance** — every new appointment automatically receives a `WAITING`
   digital token (`source = APPOINTMENT`) for its doctor and date. Token numbers are daily per
   doctor: `T-001`, `T-002`, … (`T-%03d`). The doctor row is locked with `SELECT … FOR UPDATE`
   before the next sequence number is read, and unique constraints
   `(doctor_id, token_date, token_number)` / `(doctor_id, token_date, sequence_number)` plus the
   partial unique index `uq_queue_tokens_active_appointment` (one non-cancelled token per
   appointment) are the final guards. A conflict is reported as
   `409 A token number conflict occurred. Please try again.`
2. **Token lifecycle in sync with appointments** — rescheduling cancels the old token
   (`"Appointment rescheduled"`) and issues a new one for the moved slot/date; cancelling an
   appointment cancels its token (`"Appointment cancelled"`); a doctor marking a visit `COMPLETED`
   closes the token as `COMPLETED` (`"Appointment completed"`); reception marking `NO_SHOW` closes
   it as `NO_SHOW` (`"Appointment marked no-show"`).
3. **Secure signed QR codes** — payload `MQ1.<tokenId>.<codeSecret>.<signature>` where
   `codeSecret = base64url(HMAC-SHA256(codeKey, "token:" + tokenId))` and
   `signature = base64url(HMAC-SHA256(sigKey, "MQ1." + tokenId + "." + codeSecret))`. `codeKey` and
   `sigKey` are derived from `HMAC-SHA256(baseKey, "mediqueue-qr-root-v1")`; `baseKey` is
   `QR_SIGNING_KEY` when set, otherwise it falls back to `JWT_SECRET`. No QR secret or hash is
   stored in PostgreSQL — the secret is derived from the token id and the server key, so seeded
   tokens work and a database leak alone cannot forge QR codes. Verification checks the format
   (4 parts, `MQ1`, positive numeric id ≤ 18 digits), recomputes both HMACs and compares with
   `MessageDigest.isEqual` (constant-time) before touching the database. Invalid/tampered payloads
   return `400 This QR code is not valid for MediQueue.` without any DB lookup.
4. **QR pass in the patient portal** — **My Tokens** page with Upcoming / Past / All scopes,
   paginated list and a token pass panel showing the token number, status, signed payload and a
   320×320 PNG QR code (`data:image/png;base64,…`, generated server-side with ZXing) — only while
   the token is `WAITING`. After check-in the QR disappears and the check-in record (method, time,
   staff or kiosk) is shown instead.
5. **Reception check-in, walk-in tokens and register** — **Check-in & Tokens** page:
   verify a QR payload to check a patient in (`RECEPTION_QR`), check a waiting token in manually
   (`RECEPTION_MANUAL`, two-step confirm), issue a walk-in token for a registered patient with
   no appointment today (`WALK_IN`, created directly as `CHECKED_IN` with no QR), and work a
   filterable token register (date, status, source, text query) with per-token detail panel.
6. **Public self-service kiosk** — `/kiosk` (no sign-in): paste/scan the QR payload, check in, and
   see a large token-number confirmation (doctor, department, branch, hospital, date, check-in
   time). The response deliberately excludes patient name, phone, id and appointment details; the
   audit row records `userEmail = null` and `details.method = "KIOSK_QR"`.
7. **One-time use and window rules** — a `check_ins` row with `UNIQUE(token_id)` is saved first,
   then the token flips to `CHECKED_IN`; a repeat scan (kiosk or reception, even under a race) →
   `409 This token has already been checked in.` Tokens can only be checked in on their
   `tokenDate` (`400 Check-in opens on 22 Dec 2026.` in the future, `400 The check-in window for
   this token has passed.` in the past). Cancelled → `400 …cancelled and can no longer be checked
   in.`; `NO_SHOW`/`SKIPPED` → `400 This token is closed and can no longer be checked in.`
   Walk-ins require an enabled doctor with consultation hours today and respect the daily
   capacity `Σ min(slotsPerDay, maxTokens)`.
8. **Audit trail** — `TOKEN_ISSUED`, `TOKEN_CANCELLED`, `TOKEN_CHECKED_IN`, `TOKEN_STATUS_UPDATED`
   on entity type `QUEUE_TOKEN`, with `tokenNumber`, `patientId`, `doctorId`, `tokenDate` and
   `method`/`appointmentId` where relevant; added to the Admin Audit Trail quick-action filter.
9. **Automated tests** — 45 new unit tests (`TokenServiceTest` 23, `CheckInServiceTest` 14,
   `QrCodeServiceTest` 8) and 6 MockMvc integration tests on H2 (`TokenAndCheckInIntegrationTest`)
   covering token generation, QR verification, check-in rules, kiosk anonymity, walk-in limits,
   lifecycle sync, RBAC and audit rows.

**Database changes (`database/schema.sql`, applied to `mediqueue_db`)**

| Table | Key columns & constraints |
|-------|--------------------------|
| `queue_tokens` | `id`, `sequence_number`, `token_number`, `token_date`, `source` (CHECK `APPOINTMENT/WALK_IN`), `appointment_id` (FK → `appointments`, ON DELETE SET NULL), `patient_id` (FK → `patients`, RESTRICT), `doctor_id` (FK → `doctors`, RESTRICT), `status` (CHECK `WAITING/CHECKED_IN/IN_CONSULTATION/COMPLETED/CANCELLED/NO_SHOW/SKIPPED`), `checked_in_at`, `closed_at`, `close_reason`, timestamps; UNIQUE `(doctor_id, token_date, token_number)`, UNIQUE `(doctor_id, token_date, sequence_number)`; partial unique index `uq_queue_tokens_active_appointment (appointment_id) WHERE status <> 'CANCELLED'`; indexes on `(patient_id, token_date DESC)`, `(doctor_id, token_date)`, `(status)` |
| `check_ins` | `id`, `token_id` (FK → `queue_tokens` CASCADE, **UNIQUE**), `appointment_id` (FK → `appointments`, SET NULL), `patient_id` (FK → `patients`, RESTRICT), `doctor_id` (FK → `doctors`, RESTRICT), `method` (CHECK `RECEPTION_QR/RECEPTION_MANUAL/KIOSK_QR/WALK_IN`), `checked_in_by` (FK → `users`, SET NULL — `NULL` for kiosk), `checked_in_at`, `created_at`; indexes on `(doctor_id, checked_in_at DESC)`, `(patient_id)` |

Apply schema and sample data (PowerShell, from the `MediQueue` folder):

```powershell
$env:PGPASSWORD = "MediQueue@2026"
$psql = "C:\Program Files\PostgreSQL\16\bin\psql.exe"
& $psql -U mediqueue -h 127.0.0.1 -d mediqueue_db -v ON_ERROR_STOP=1 -f .\database\schema.sql
& $psql -U mediqueue -h 127.0.0.1 -d mediqueue_db -v ON_ERROR_STOP=1 -f .\database\sample-data.sql
& $psql -U mediqueue -h 127.0.0.1 -d mediqueue_db -c "\d queue_tokens"
& $psql -U mediqueue -h 127.0.0.1 -d mediqueue_db -c "\d check_ins"
Remove-Item Env:PGPASSWORD
```

Seeded Phase 5 data (fictional): Asha Rao has a `COMPLETED` token (`T-001`, Dr. Vikram Mehta, last
Monday) with a `RECEPTION_QR` check-in row, and a `WAITING` token (`T-001`, next Monday 09:00,
with a live QR pass) for her upcoming appointment. The sample script is idempotent.

**REST API summary** (full request/response reference: `docs/api-documentation/tokens-and-checkin.md`)

| Method | Path | Access | Purpose |
|--------|------|--------|---------|
| GET | `/api/patients/me/tokens?scope=upcoming\|past\|all&page=&size=` | `PATIENT` | Own tokens |
| GET | `/api/patients/me/tokens/{id}` | `PATIENT` | Own token detail with signed QR (waiting only) and check-in summary |
| GET | `/api/reception/tokens?date=&doctorId=&status=&source=&query=&page=&size=` | `RECEPTIONIST` | Filterable token register |
| GET | `/api/reception/tokens/{id}` | `RECEPTIONIST` | Token detail with QR (waiting only) and check-in summary |
| POST | `/api/reception/check-ins/qr` | `RECEPTIONIST` | Verify QR and check in (`RECEPTION_QR`) |
| PATCH | `/api/reception/tokens/{id}/check-in` | `RECEPTIONIST` | Manual check-in (`RECEPTION_MANUAL`) |
| POST | `/api/reception/tokens/walk-in` | `RECEPTIONIST` | Issue same-day walk-in token (201) |
| POST | `/api/kiosk/check-in` | **Public** (no auth) | Self-service kiosk QR check-in (`KIOSK_QR`) |

Frontend routes: `/kiosk` (public), `/patient/tokens` (patient sidebar **My Tokens**),
`/reception/check-in` (reception sidebar **Check-in & Tokens**).

**Validation rules enforced by the backend**

- QR payload: format `MQ1.<id>.<secret>.<signature>`, constant-time HMAC check; blank payload →
  `400` with `fieldErrors.qrPayload`; garbage/tampered → `400 This QR code is not valid for
  MediQueue.`
- Check-in order: token not found → `404 Token not found.`; already checked in (`CHECKED_IN`,
  `IN_CONSULTATION`, `COMPLETED`) → `409 This token has already been checked in.`; `CANCELLED` →
  `400 This token has been cancelled and can no longer be checked in.`; `NO_SHOW`/`SKIPPED` →
  `400 This token is closed and can no longer be checked in.`; wrong date → `400` window message;
  disabled doctor/department/branch/hospital → `400 This doctor is not available for check-in today.`
- Walk-in: patient must exist and be enabled (`404 Patient not found.` / `400 …disabled…`);
  doctor must be visible in the catalog (`404 Doctor not found.`); doctor needs an enabled schedule
  for today's weekday (`400 <Doctor Name> has no consultation hours today. Walk-in tokens cannot be
  issued.`); today's non-cancelled token count must stay below `Σ min(slotsPerDay, maxTokens)`
  (`409 Today's token limit for <Doctor Name> has been reached (<n> tokens).`).
- Patient token scope must be `upcoming`, `past` or `all` → else `400 Unknown scope. Use upcoming,
  past or all.` Size clamped to `1..100`. Another patient's token id → `404 Token not found.`

---

## Phase 6 — Real-time queue management (complete)

**Objective:** turn checked-in tokens into a live, real-time queue per doctor and date. Doctors
call the next patient, recall or skip a called token, and start/complete consultations from a
queue console; reception watches every doctor's queue and can call, recall or skip on their
behalf; patients follow their token, patients ahead, estimated wait and consultation status
without refreshing; and a public waiting-room display streams the current token over WebSocket.
PostgreSQL stays the system of record; Redis coordinates broadcasts across backend instances and
caches the latest snapshot. Everything is conventional rule-based code — no AI or ML.

**What was built**

1. **Schema** — `queue_tokens` gains `called_at`, `call_count`, `consultation_started_at`,
   `consultation_completed_at` plus index `idx_queue_tokens_doctor_date_status`; new table
   `queue_events` records every call/recall/skip/consultation transition.
2. **Queue state machine (`QueueService`)** — today-only actions with the doctor row locked
   (`SELECT … FOR UPDATE`), conflict → 409, every action writes `queue_events` + `audit_logs` in
   the same transaction. Completing a consultation also marks a linked `BOOKED` appointment as
   `COMPLETED`.
3. **Real-time broadcast (`QueueBroadcastService`)** — after the transaction commits, the
   privacy-safe `QueueSnapshot` is cached in Redis (`mediqueue:queue:latest:{doctorId}:{date}`,
   15-minute TTL), published on channel `mediqueue:queue:updates`, and relayed by every backend
   instance to its local STOMP subscribers; if Redis is down it falls back to local delivery.
4. **WebSocket (STOMP over native WebSocket)** — endpoint `/ws`, simple broker `/topic`, topic
   `/topic/queue/{doctorId}/{yyyy-MM-dd}`. `StompAuthChannelInterceptor` validates an optional
   `Authorization: Bearer <jwt>` on `CONNECT` (signature, expiry, Redis denylist, enabled account)
   and restricts `SUBSCRIBE` to the queue-topic pattern.
5. **REST APIs** — doctor queue view + five actions, reception board + three actions, patient
   live position, and two anonymous kiosk-display endpoints.
6. **Frontend** — `@stomp/stompjs` client with auto-reconnect; doctor **Live Queue** console;
   reception **Live Queues** board; patient **My Tokens** live queue panel; public
   `/queue-display` waiting-room screen with 10-second REST polling fallback; live badges, event
   feed, capability-driven action buttons and audit-trail filters.
7. **Automated tests** — 57 new tests: `QueueServiceTest` 35, `QueueBroadcastServiceTest` 6,
   `StompAuthChannelInterceptorTest` 10 and 6 MockMvc integration tests on H2
   (`QueueIntegrationTest`) covering the full call → recall → start → complete flow, skip reasons,
   error statuses, reception board, RBAC, patient position/estimate/ownership, kiosk anonymity,
   privacy of broadcast payloads, events and audit rows.

**Database changes (`database/schema.sql`, applied to `mediqueue_db`)**

| Table | Key columns & constraints |
|-------|--------------------------|
| `queue_tokens` (altered) | `called_at TIMESTAMPTZ`, `call_count INTEGER NOT NULL DEFAULT 0`, `consultation_started_at TIMESTAMPTZ`, `consultation_completed_at TIMESTAMPTZ`; index `idx_queue_tokens_doctor_date_status (doctor_id, token_date, status)` |
| `queue_events` (new) | `id`, `doctor_id` (FK → `doctors` CASCADE), `token_id` (FK → `queue_tokens` CASCADE), `patient_id` (FK → `patients`, SET NULL), `token_date`, `event_type` (CHECK `TOKEN_CALLED/TOKEN_RECALLED/TOKEN_SKIPPED/CONSULTATION_STARTED/CONSULTATION_COMPLETED`), `token_number`, `sequence_number` (> 0), `actor_id` (FK → `users`, SET NULL), `actor_role`, `from_status`, `to_status`, `note`, `created_at`; indexes on `(doctor_id, token_date, created_at DESC)` and `(token_id)` |

Apply and verify (PowerShell, from the `MediQueue` folder). Phase 6 adds no seed rows, so
`sample-data.sql` does not need to be re-run unless you are recreating the database:

```powershell
$env:PGPASSWORD = "MediQueue@2026"
$psql = "C:\Program Files\PostgreSQL\16\bin\psql.exe"
& $psql -U mediqueue -h 127.0.0.1 -d mediqueue_db -v ON_ERROR_STOP=1 -f .\database\schema.sql
& $psql -U mediqueue -h 127.0.0.1 -d mediqueue_db -c "\d queue_tokens"
& $psql -U mediqueue -h 127.0.0.1 -d mediqueue_db -c "\d queue_events"
& $psql -U mediqueue -h 127.0.0.1 -d mediqueue_db -c "SELECT column_name FROM information_schema.columns WHERE table_name = 'queue_tokens' AND column_name IN ('called_at','call_count','consultation_started_at','consultation_completed_at') ORDER BY column_name;"
Remove-Item Env:PGPASSWORD
```

**REST API summary** (full request/response reference: `docs/api-documentation/realtime-queue.md`)

| Method | Path | Access | Purpose |
|--------|------|--------|---------|
| GET | `/api/doctor/queue?date=YYYY-MM-DD` | `DOCTOR` | Own queue view (snapshot, now serving, called, waiting with patient details, not checked in, recently closed, recent events, capability flags) |
| POST | `/api/doctor/queue/call-next` | `DOCTOR` | Call the next waiting token |
| POST | `/api/doctor/queue/recall` | `DOCTOR` | Recall the called token (increments call count) |
| POST | `/api/doctor/queue/skip` | `DOCTOR` | Skip the called token with an optional reason (max 200 chars) |
| POST | `/api/doctor/queue/start-consultation` | `DOCTOR` | Move the called token to `IN_CONSULTATION` |
| POST | `/api/doctor/queue/complete-consultation` | `DOCTOR` | Complete the consultation (and linked `BOOKED` appointment) |
| GET | `/api/reception/queue?date=YYYY-MM-DD&doctorId=` | `RECEPTIONIST` | Board of every visible enabled doctor's queue |
| POST | `/api/reception/queue/{doctorId}/call-next` | `RECEPTIONIST` | Call next for a doctor |
| POST | `/api/reception/queue/{doctorId}/recall` | `RECEPTIONIST` | Recall the called token |
| POST | `/api/reception/queue/{doctorId}/skip` | `RECEPTIONIST` | Skip the called token (optional reason) |
| GET | `/api/patients/me/tokens/{id}/queue` | `PATIENT` (own) | Live position: `patientsAhead`, `estimatedWaitMinutes`, `positionLabel`, snapshot |
| GET | `/api/kiosk/queue/doctors` | **Public** (no auth) | Doctors available for the public display |
| GET | `/api/kiosk/queue/{doctorId}?date=YYYY-MM-DD` | **Public** (no auth) | Privacy-safe `QueueSnapshot` for the public display |

**WebSocket summary**

- STOMP endpoint `ws://localhost:8080/ws` (Vite proxies `/ws` from `ws://localhost:5173/ws`).
- Topic `/topic/queue/{doctorId}/{yyyy-MM-dd}`; `CONNECT` accepts an optional `Authorization: Bearer <jwt>`
  header (invalid/expired/revoked/disabled → STOMP `ERROR` + disconnect); `SUBSCRIBE` is allow-listed
  to that single pattern. Snapshots are pushed after each committed change; clients load the
  initial state over REST.
- Redis: channel `mediqueue:queue:updates`, latest-snapshot key
  `mediqueue:queue:latest:{doctorId}:{yyyy-MM-dd}` (TTL 15 min). Set
  `QUEUE_REDIS_BROADCAST_ENABLED=false` to disable Redis fan-out.

Frontend routes: `/doctor/queue` (doctor sidebar **Live Queue**), `/reception/queue` (reception
sidebar **Live Queues**), `/patient/tokens` (live panel inside the token pass), `/queue-display`
(public waiting-room display, linked from the landing page).

**Queue rules enforced by the backend**

- State machine: `CHECKED_IN (waiting) → CHECKED_IN (called) → IN_CONSULTATION → COMPLETED`;
  a called token can be recalled (`calledAt = now`, `callCount + 1`) or skipped (`SKIPPED`,
  `closedAt`, `closeReason`). Only **today's** queue (`date = today` in the server clock) accepts
  actions; viewing other dates is read-only.
- Calling the next patient requires no consultation in progress and no pending called token:
  `409 Complete the current consultation for token T-00x before calling the next patient.` /
  `409 Token T-00x is already called. Start the consultation, recall or skip it first.` /
  `400 There are no checked-in patients waiting in the queue.`
- Recall/skip without a called token → `400 No patient is currently called. Call the next patient first.`
- Start consultation: `400 Call a patient before starting the consultation.` /
  `409 A consultation is already in progress for token T-00x.`
- Complete consultation without one in progress → `400 No consultation is currently in progress.`
- Skip reason: optional, trimmed, max 200 characters (`400` with `fieldErrors.reason`), default
  `Patient did not respond when called`.
- Unavailable/disabled/hidden doctor → `400 This doctor is not available for live queue actions.`
- Patient live position: `IN_CONSULTATION` → 0 ahead *"You are with the doctor now."*; called →
  0 ahead *"Your token has been called. Please proceed to the doctor's room."*; waiting → ahead =
  (1 if a doctor is in consultation) + (1 if a token is called) + waiting tokens with a lower
  sequence number; estimated wait = ahead × doctor's `consultationDurationMinutes` (fallback 15);
  not checked in / future / past / closed tokens show an explanatory label and `inLiveQueue=false`.
  Another patient's token → `404 Token not found.`
- Privacy: `QueueSnapshot` / `QueueBoardItem` contain only token numbers, sequence numbers,
  called flags/timestamps and counts. Patient names/phones appear only in the doctor and reception
  views and in the patient's own view.

**Events and audit actions written per transition**

| Action | `queue_events.event_type` | `audit_logs.action` |
|--------|---------------------------|---------------------|
| Call next | `TOKEN_CALLED` | `QUEUE_TOKEN_CALLED` |
| Recall | `TOKEN_RECALLED` | `QUEUE_TOKEN_RECALLED` |
| Skip | `TOKEN_SKIPPED` | `QUEUE_TOKEN_SKIPPED` |
| Start consultation | `CONSULTATION_STARTED` | `CONSULTATION_STARTED` |
| Complete consultation | `CONSULTATION_COMPLETED` | `CONSULTATION_COMPLETED` (+ `APPOINTMENT_COMPLETED` when the linked appointment was `BOOKED`) |

---

## Phase 7 — Notifications (complete)

**Objective:** give every patient, doctor and receptionist a persisted in-app notification centre
that reacts to real appointment, token and queue events. Booking, rescheduling, cancellation,
visit completion/no-show, token issuance, check-in, queue call/recall/skip, near-turn alerts and
consultation progress each create notification rows on the server, scoped per user, with a day-before
appointment reminder job. PostgreSQL is the single store for notifications; everything is
conventional rule-based code — no AI/ML and no external SMS/WhatsApp gateway.

**What was built**

1. **Schema** — new `notifications` table (16 notification types, 5 categories, read/readAt
   consistency check, unique `(user_id, dedupe_key)` index, per-user listing and unread indexes).
2. **Notification service (`NotificationService`)** — one transactional `create(...)` helper used
   by every event hook (length truncation, dedupe pre-check + unique-index race handling, skipped
   when the recipient is null) plus the per-user inbox operations (list/filter/page, unread count,
   idempotent mark-read, mark-all-read) with audit entries for reads.
3. **Event wiring** — `AuthService.register` (welcome), `AppointmentService`
   (booked/rescheduled/cancelled/status changed), `TokenService.issueWalkIn` (walk-in token),
   `CheckInService` (checked in, kiosk alert to reception) and `QueueService`
   (called/recalled/skipped/consultation started/completed + near-turn for the first waiting
   patient). Notifications are inserted in the same transaction as the triggering action.
4. **Appointment reminder job** — `NotificationReminderJob` (`@EnableScheduling`) runs
   `sendAppointmentReminders()` (day-before, one reminder per `BOOKED` appointment dated tomorrow,
   deduped per appointment + date).
5. **REST APIs** — `GET /api/notifications`, `GET /api/notifications/unread-count`,
   `PATCH /api/notifications/{id}/read`, `POST /api/notifications/read-all`; every signed-in role
   can read and update only their own inbox (another user's id → `404 Notification not found.`).
6. **Frontend** — shared `/notifications` page for every portal (category pills, unread highlight,
   filter `All`/`Unread`, pagination, **Mark as read**, **Mark all as read**, **Open** deep links,
   empty/loading/error states), unread badge in the sidebar and topbar bell for every role
   (`useUnreadNotifications`: 25-second polling, refresh on window focus and after read actions),
   two new admin audit-trail quick actions and a Phase 7 note on the landing page.
7. **Automated tests** — 43 new tests: `NotificationServiceTest` 33, `NotificationReminderJobTest`
   3 and 7 MockMvc integration tests on H2 (`NotificationIntegrationTest`) covering inbox
   ownership/read/audit behaviour, every fan-out rule, dedupe, the reminder job and authentication
   for every role.

**Database changes (`database/schema.sql`, applied to `mediqueue_db`)**

| Table | Key columns & constraints |
|-------|--------------------------|
| `notifications` (new) | `id BIGSERIAL PK`, `user_id` (FK → `users` ON DELETE CASCADE), `type` (CHECK in the 16 types), `title` (≤ 160, non-blank), `message` (≤ 600, non-blank), `link`, `entity_type`, `entity_id`, `dedupe_key`, `is_read BOOLEAN NOT NULL DEFAULT FALSE`, `read_at TIMESTAMPTZ`, `created_at TIMESTAMPTZ NOT NULL DEFAULT now()`; CHECK `read_at` is set if and only if `is_read`; unique index `uq_notifications_dedupe (user_id, dedupe_key)`; indexes `idx_notifications_user_created (user_id, created_at DESC, id DESC)` and `idx_notifications_user_unread (user_id, is_read)` |

Apply and verify (PowerShell, from the `MediQueue` folder). Phase 7 adds no seed rows, so
`sample-data.sql` does not need to be re-run unless you are recreating the database:

```powershell
$env:PGPASSWORD = "MediQueue@2026"
$psql = "C:\Program Files\PostgreSQL\16\bin\psql.exe"
& $psql -U mediqueue -h 127.0.0.1 -d mediqueue_db -v ON_ERROR_STOP=1 -f .\database\schema.sql
& $psql -U mediqueue -h 127.0.0.1 -d mediqueue_db -c "\d notifications"
& $psql -U mediqueue -h 127.0.0.1 -d mediqueue_db -c "SELECT conname FROM pg_constraint WHERE conrelid = 'notifications'::regclass ORDER BY conname;"
Remove-Item Env:PGPASSWORD
```

**REST API summary** (full request/response reference: `docs/api-documentation/notifications.md`)

| Method | Path | Access | Purpose |
|--------|------|--------|---------|
| GET | `/api/notifications?filter=all\|unread&page=0&size=10` | Any authenticated role (own inbox) | Paged notifications, newest first |
| GET | `/api/notifications/unread-count` | Any authenticated role (own inbox) | `{ "unread": n }` for badges |
| PATCH | `/api/notifications/{id}/read` | Any authenticated role (own row only) | Mark one notification read (idempotent, audited once) |
| POST | `/api/notifications/read-all` | Any authenticated role (own inbox) | Mark all unread notifications read → `{ "updated": n, "unread": 0 }` |

**Notification catalogue and fan-out** (16 types in 5 categories)

| Event | Notification type(s) | Recipients |
|-------|----------------------|------------|
| Patient registers | `WELCOME` (ACCOUNT) | Patient |
| Appointment booked | `APPOINTMENT_BOOKED` (APPOINTMENT) | Patient (`Appointment confirmed`, mentions token), doctor (`New appointment booked`) |
| Appointment rescheduled | `APPOINTMENT_RESCHEDULED` | Patient, new doctor; previous doctor when the doctor changed (`Appointment moved to another doctor`) |
| Appointment cancelled | `APPOINTMENT_CANCELLED` | Patient, doctor unless the doctor cancelled; enabled receptionists (`Appointment slot released`) only when the patient cancelled |
| Appointment marked `COMPLETED` / `NO_SHOW` by reception or doctor | `APPOINTMENT_COMPLETED` / `APPOINTMENT_NO_SHOW` | Patient |
| Walk-in token issued | `TOKEN_ISSUED` (+ `QUEUE_NEAR_TURN` if first in queue) | Patient |
| Token checked in | `TOKEN_CHECKED_IN`; `KIOSK_CHECK_IN` for kiosk QR only | Patient; enabled receptionists for a kiosk check-in |
| Token called / recalled / skipped | `TOKEN_CALLED` / `TOKEN_RECALLED` / `TOKEN_SKIPPED` | Patient |
| Token becomes first checked-in patient waiting | `QUEUE_NEAR_TURN` (dedupe `NEAR_TURN:{tokenId}`) | Patient (once per token) |
| Consultation started / completed | `CONSULTATION_STARTED` / `CONSULTATION_COMPLETED` | Patient |
| Day-before reminder job | `APPOINTMENT_REMINDER` (dedupe `APPOINTMENT_REMINDER:{appointmentId}:{yyyy-MM-dd}`) | Patient of every `BOOKED` appointment dated tomorrow |

**Reminder job and configuration**

- `NotificationReminderJob` runs on Spring's scheduler: `app.notifications.reminder-enabled`
  (env `NOTIFICATION_REMINDER_ENABLED`, default `true`), `reminder-initial-delay-ms`
  (`NOTIFICATION_REMINDER_INITIAL_DELAY_MS`, default `60000`),
  `reminder-interval-ms` (`NOTIFICATION_REMINDER_INTERVAL_MS`, default `1800000`). The test profile
  disables it. Errors are caught and logged so a failed run never affects the API.

Frontend routes: `/notifications` (sidebar **Notifications** + topbar bell in every portal; no role
restriction beyond sign-in). The notification centre is linked in `AppLayout.jsx` for PATIENT,
DOCTOR, RECEPTIONIST, ADMIN, LAB_STAFF and PHARMACY_STAFF.

**Rules enforced by the backend**

- Every inbox query is keyed by the authenticated user's id; another user's notification id → `404`
  (`Notification not found.`) and cannot be read or marked.
- `filter` accepts only `all` or `unread` (case-insensitive, blank → `all`); anything else →
  `400 Unknown filter. Use all or unread.` `page` clamps to `0`, `size` clamps to `1..100`.
- `title` ≤ 160, `message` ≤ 600, `link` ≤ 200, `dedupe_key` ≤ 160 characters (truncated before
  insert); recipients are never guessed — missing/disabled accounts simply receive nothing.
- Notifications are written inside the triggering transaction; a rolled-back action leaves no
  notification behind.
- `markRead` is idempotent and audits `NOTIFICATION_READ` once; `read-all` audits
  `NOTIFICATIONS_READ_ALL` only when at least one row changed.
- Links are server-generated internal app paths (`/patient/tokens`, `/doctor/appointments`,
  `/reception/queue`, …); the UI only navigates to links that start with a single `/`.
- Completing a consultation from the queue console closes the linked `BOOKED` appointment directly
  and sends `CONSULTATION_COMPLETED` only (no second `APPOINTMENT_COMPLETED` notification).
- **Optional extension (not wired):** outbound SMS/WhatsApp could be added later behind an
  interface invoked from `NotificationService` using env-var credentials; no external gateway is
  called in this phase.

**Audit actions added**

| Action | When | Entity / details |
|--------|------|------------------|
| `NOTIFICATION_READ` | Notification marked read for the first time | `NOTIFICATION` / id, `{"type":"…"}` |
| `NOTIFICATIONS_READ_ALL` | Mark-all-read changed ≥ 1 row | `USER` / user id, `{"updated":n}` |

Generation itself is not audited separately because the triggering events already write
`audit_logs` rows (`APPOINTMENT_BOOKED`, `TOKEN_CHECKED_IN`, `QUEUE_TOKEN_CALLED`, …).

---

## Phase 8 — Laboratory & pharmacy service queues (complete)

**Objective:** give hospitals two independent service queues — **laboratory** and **pharmacy** — with
their own counters, token numbering and staff consoles. Doctors raise separate laboratory and
pharmacy service orders for patients they have an appointment with; `LAB_STAFF` and
`PHARMACY_STAFF` run their counters (call next, recall, skip, start, complete, cancel); patients
follow live service tokens with position/estimate and are notified about every service event; a
public display shows lab/pharmacy queues without exposing patient identity. Everything is
conventional rule-based code on PostgreSQL (no AI/ML); Redis is used only for queue fan-out and a
short-lived latest-snapshot cache.

**What was built**

1. **Schema** — two new tables: `service_queues` (one row per physical counter, linked to a branch,
   typed `LABORATORY` or `PHARMACY`, unique `(branch_id, code)`) and `service_tokens` (one row per
   service request with daily per-queue sequence and token number like `L-001` / `P-001`, status,
   call counters, timestamps, close reason, links to patient, optional appointment and ordering
   doctor). The `notifications.type` CHECK was extended with the six `SERVICE_TOKEN_*` types
   (22 types in 6 categories now).
2. **Entities & repositories** — `ServiceQueue`, `ServiceToken`, `ServiceType`
   (`LABORATORY` → prefix `L`, `PHARMACY` → prefix `P`), `ServiceTokenStatus`
   (`WAITING, CALLED, IN_SERVICE, COMPLETED, SKIPPED, CANCELLED`), `ServiceQueueRepository`
   (enabled queues by type/branch, row-locking `findByIdForUpdate`), `ServiceTokenRepository`
   (daily queue ordering, `findTop…` for the next sequence number, patient/doctor history).
3. **`ServiceQueueService`** — doctor order creation, staff board/view, the service state machine,
   token cancellation, patient token list with position/estimate, and the public kiosk snapshot.
   Every staff mutation locks the `service_queues` row (`SELECT … FOR UPDATE`), re-validates the
   type scope of the URL (`/api/lab/**` vs `/api/pharmacy/**`), is allowed for **today only** in
   the server clock, and publishes a live snapshot after commit.
4. **Controllers** — `DoctorServiceOrderController` (`/api/doctor/service-orders`),
   `ServiceQueueController` (`/api/{lab|pharmacy}/queue`), `PatientServiceTokenController`
   (`/api/patients/me/service-tokens`), `KioskServiceQueueController`
   (`/api/kiosk/service-queue`, anonymous).
5. **Notifications** — `NotificationService.serviceTokenIssued / Called / Recalled / Skipped /
   Completed / Cancelled` (category `SERVICE`, link `/patient/service-tokens`, generated in the same
   transaction as the action). Service staff do not receive patient-facing notifications.
6. **Real-time** — `ServiceQueueBroadcastService` mirrors `QueueBroadcastService`: after-commit
   publish to Redis channel `mediqueue:service-queue:updates` (latest snapshot cached at
   `mediqueue:service-queue:latest:{queueId}:{date}`, 15-minute TTL) with a local fallback when Redis
   is down; STOMP topic `/topic/service-queue/{queueId}/{yyyy-MM-dd}` allow-listed in
   `StompAuthChannelInterceptor`. Snapshot type is `SERVICE_QUEUE_UPDATED` and contains only token
   numbers, call timestamps/counts and queue totals — never names, phones or notes.
7. **Frontend** —
   - `LAB_STAFF` → `/lab/queue` and `PHARMACY_STAFF` → `/pharmacy/queue`: shared
     `ServiceQueueConsolePage` (queue picker, date picker, live board via `useServiceQueueLive`,
     **Call next patient / Recall called patient / Skip called patient / Start service / Complete
     service**, inline skip reason and cancel-token forms, in-service and called cards, waiting list,
     recently closed list with outcomes).
   - `DOCTOR` → `/doctor/service-orders`: `DoctorServiceOrdersPage` shows the doctor's laboratory and
     pharmacy counters, a patient picker limited to their own patients, service-type toggle, service
     name suggestions (datalist), notes, and the list of orders they raised.
   - `PATIENT` → `/patient/service-tokens`: `PatientServiceTokensPage` lists all service tokens with
     live position label, patients ahead, estimated wait and average service time; auto-refreshes
     every 12 s while any token is active.
   - Public `/service-display`: `ServiceQueueDisplayPage` — no sign-in, counter selector, large
     `ServiceSnapshotBoard` (now serving, called, waiting next, counts), live WebSocket with 10 s
     polling fallback.
   - `AppLayout`/`roleHome`: new nav items and role homes; `/portal` now redirects each role to its
     home (`PortalPlaceholderPage` → `Navigate`); notification centre shows the **Service** category;
     audit trail quick actions include all seven service actions; landing page describes Phase 8.
8. **Automated tests** — 27 new tests across 3 new classes plus 10 new/updated tests in existing
   classes (see **Testing**).

**Database changes (`database/schema.sql`, applied to `mediqueue_db`)**

| Table | Key columns & constraints |
|-------|--------------------------|
| `service_queues` (new) | `id BIGSERIAL PK`, `branch_id` (FK → `branches` ON DELETE CASCADE), `service_type` (CHECK `LABORATORY`/`PHARMACY`), `name` (≤ 120, non-blank), `code` (≤ 20, uppercase `^[A-Z0-9-]{2,20}$`), `description` (≤ 500), `avg_service_minutes` (1–120, default 10), `enabled BOOLEAN NOT NULL DEFAULT TRUE`, `created_at`, `updated_at`; unique `(branch_id, code)`; indexes `idx_service_queues_branch`, `idx_service_queues_type` |
| `service_tokens` (new) | `id BIGSERIAL PK`, `queue_id` (FK → `service_queues` ON DELETE RESTRICT), `token_date DATE NOT NULL`, `sequence_number > 0`, `token_number` (≤ 20, e.g. `L-001`, `P-001`), `patient_id` (FK → `patients` ON DELETE RESTRICT), `appointment_id` (FK → `appointments` ON DELETE SET NULL), `doctor_id` (FK → `doctors` ON DELETE SET NULL), `service_name` (≤ 160, non-blank), `notes` (≤ 500), `status` (CHECK `WAITING`/`CALLED`/`IN_SERVICE`/`COMPLETED`/`SKIPPED`/`CANCELLED`, default `WAITING`), `called_at`, `call_count ≥ 0`, `service_started_at`, `completed_at`, `closed_at`, `close_reason` (≤ 200), `issued_by` (FK → `users` ON DELETE SET NULL), `created_at`, `updated_at`; unique `(queue_id, token_date, token_number)` and `(queue_id, token_date, sequence_number)` |
| `notifications.type` (extended) | CHECK now allows 22 types including `SERVICE_TOKEN_ISSUED`, `SERVICE_TOKEN_CALLED`, `SERVICE_TOKEN_RECALLED`, `SERVICE_TOKEN_SKIPPED`, `SERVICE_TOKEN_COMPLETED`, `SERVICE_TOKEN_CANCELLED` (category `SERVICE`) |

`database/sample-data.sql` now also seeds **6 service queues** (one laboratory and one pharmacy
counter at each of the three branches: `LAB-1` / `PHARM-1`) using idempotent
`INSERT … SELECT … ON CONFLICT DO NOTHING`. No service tokens are seeded.

Apply and verify (PowerShell, from the `MediQueue` folder):

```powershell
$env:PGPASSWORD = "MediQueue@2026"
$psql = "C:\Program Files\PostgreSQL\16\bin\psql.exe"

# 1. Schema (idempotent; adds service_queues, service_tokens, extends notifications.type)
& $psql -U mediqueue -h localhost -d mediqueue_db -v ON_ERROR_STOP=1 -f .\database\schema.sql

# 2. Sample service queues (idempotent)
& $psql -U mediqueue -h localhost -d mediqueue_db -v ON_ERROR_STOP=1 -f .\database\sample-data.sql

# 3. Verify tables and seeded counters
& $psql -U mediqueue -h localhost -d mediqueue_db -c "\d service_queues" -c "\d service_tokens"
& $psql -U mediqueue -h localhost -d mediqueue_db -c "SELECT q.id, q.service_type, q.code, q.name, b.code AS branch FROM service_queues q JOIN branches b ON b.id = q.branch_id ORDER BY q.id;"
& $psql -U mediqueue -h localhost -d mediqueue_db -c "SELECT count(*) AS service_tokens FROM service_tokens;"
```

Expected: 6 rows in `service_queues` (HINJEWADI/KOTHRUD/RIVERSIDE × PHARMACY/LABORATORY) and
`service_tokens` count `0` on a fresh seed.

**REST API summary** (full reference with samples: `docs/api-documentation/service-queues.md`)

| Method & path | Role | Purpose |
|---------------|------|---------|
| `GET /api/doctor/service-orders/context` | DOCTOR | Doctor's branch queues (lab + pharmacy) and patients with appointments |
| `GET /api/doctor/service-orders` | DOCTOR | Service orders raised by this doctor (newest first, all dates) |
| `POST /api/doctor/service-orders` | DOCTOR | Create a `LABORATORY` or `PHARMACY` service token (201; patient must have an appointment with the doctor) |
| `GET /api/lab/queue?date=` · `GET /api/lab/queue/{queueId}` | LAB_STAFF (type must be LABORATORY) | Laboratory board / live counter view with capability flags |
| `POST /api/lab/queue/{queueId}/call-next` · `/recall` · `/skip` · `/start-service` · `/complete-service` | LAB_STAFF | Counter actions (today only, row-locked) |
| `POST /api/lab/queue/{queueId}/tokens/{tokenId}/cancel` | LAB_STAFF | Cancel a `WAITING`/`CALLED` token (optional `{ "reason": "…" }`) |
| `GET /api/pharmacy/queue…` | PHARMACY_STAFF (type must be PHARMACY) | Identical pharmacy endpoints; a lab role on `/api/pharmacy/**` → 403 and vice versa |
| `GET /api/patients/me/service-tokens` | PATIENT | Own service tokens with live position, patients ahead, estimated wait, average service time |
| `GET /api/kiosk/service-queue/queues` · `GET /api/kiosk/service-queue/{queueId}?date=` | Anonymous | Enabled visible counters and privacy-safe snapshot for `/service-display` |

**Service token state machine**

```text
WAITING ──call-next──▶ CALLED ──recall──▶ CALLED (calledAt/callCount updated)
                         │  ├──skip──▶ SKIPPED        (closed)
                         │  └──start-service──▶ IN_SERVICE ──complete-service──▶ COMPLETED (closed)
WAITING ──cancel──▶ CANCELLED (closed)        CALLED ──cancel──▶ CANCELLED (closed)
```

| From | Action | To | Side effects |
|------|--------|----|--------------|
| — | Doctor creates order | `WAITING` | Daily sequence `%03d` with `L-`/`P-` prefix; notification `SERVICE_TOKEN_ISSUED`; audit `SERVICE_TOKEN_ISSUED` |
| `WAITING` (next lowest sequence) | `call-next` | `CALLED` | `calledAt = now`, `callCount + 1`; notification `SERVICE_TOKEN_CALLED`; audit `SERVICE_TOKEN_CALLED` |
| `CALLED` | `recall` | `CALLED` | `calledAt = now`, `callCount + 1`; notification `SERVICE_TOKEN_RECALLED`; audit `SERVICE_TOKEN_RECALLED` |
| `CALLED` | `skip` | `SKIPPED` | `closedAt = now`, `closeReason` (default `Patient did not respond when called`); notification `SERVICE_TOKEN_SKIPPED`; audit `SERVICE_TOKEN_SKIPPED` |
| `CALLED` | `start-service` | `IN_SERVICE` | `serviceStartedAt = now`; audit `SERVICE_STARTED` (no notification) |
| `IN_SERVICE` | `complete-service` | `COMPLETED` | `completedAt = closedAt = now`, `closeReason 'Service completed'`; notification `SERVICE_TOKEN_COMPLETED`; audit `SERVICE_COMPLETED` (extra `durationSeconds`) |
| `WAITING` / `CALLED` | `cancel` | `CANCELLED` | `closedAt = now`, `closeReason` (default `Cancelled at the counter`, truncated to 200); notification `SERVICE_TOKEN_CANCELLED`; audit `SERVICE_TOKEN_CANCELLED` |

**Rules and errors enforced on the server**

- Only **today's** tokens are actionable; viewing another date is read-only and every capability flag
  (`canCallNext`, `canRecall`, `canSkip`, `canStartService`, `canCompleteService`) is `false`.
- A queue must be visible (its own `enabled = TRUE` and branch, hospital, department chain enabled
  and hospital not deleted); otherwise `400 This service queue is not available for live queue
  actions.` and the queue is hidden from kiosk/doctor listings.
- A queue is presented as unavailable at a branch when no enabled visible queue of that type exists
  (`400 No laboratory service queue is available at <Branch>.` / `No pharmacy …`).
- Doctor orders require a doctor–patient appointment relationship and an enabled patient account.
- Token numbering is unique per `(queue, date)`; a unique-constraint race returns
  `409 A service token number conflict occurred. Please try again.`
- Queue conflicts: `409 Complete the current service for token X before calling the next patient.`,
  `409 Token X is already called. Start the service, recall or skip it first.`,
  `409 A service is already in progress for token X.`,
  `409 Only waiting or called tokens can be cancelled.`
- Empty/out-of-order actions: `400 There are no patients waiting in this queue.`,
  `400 No patient is currently called. Call the next patient first.`,
  `400 Call a patient before starting the service.`, `400 No service is currently in progress.`
- Reason fields (`skip`, `cancel`) are validated by `@Size(max = 200)` → `400` with
  `fieldErrors.reason`; blank reasons fall back to the defaults above.
- Cross-type access is rejected by the URL scope (`/api/lab/**` requires `LAB_STAFF`,
  `/api/pharmacy/**` requires `PHARMACY_STAFF`; the service also checks `queue.serviceType`).

**Notifications added** (all category `SERVICE`, link `/patient/service-tokens`, entity
`SERVICE_TOKEN`)

| Type | Title pattern |
|------|---------------|
| `SERVICE_TOKEN_ISSUED` | `Laboratory token issued — L-001` / `Pharmacy token issued — P-001` |
| `SERVICE_TOKEN_CALLED` | `Laboratory token called — L-001` |
| `SERVICE_TOKEN_RECALLED` | `Laboratory token recalled — L-001` |
| `SERVICE_TOKEN_SKIPPED` | `Laboratory token skipped — L-001` (message includes the reason) |
| `SERVICE_TOKEN_COMPLETED` | `Laboratory service completed` / `Pharmacy service completed` (message: collect reports / collect medicines) |
| `SERVICE_TOKEN_CANCELLED` | `Laboratory token cancelled — L-001` (message includes the reason) |

**Audit actions added**

| Action | When | Entity / details |
|--------|------|------------------|
| `SERVICE_TOKEN_ISSUED` | Doctor creates a service order | `SERVICE_TOKEN` / token id, tokenNumber, tokenDate, queueId, serviceType, patientId, serviceName, status, doctorId, appointmentId |
| `SERVICE_TOKEN_CALLED` | `call-next` | Same + `callCount` |
| `SERVICE_TOKEN_RECALLED` | `recall` | Same + `callCount` |
| `SERVICE_TOKEN_SKIPPED` | `skip` | Same + `reason` |
| `SERVICE_STARTED` | `start-service` | Same |
| `SERVICE_COMPLETED` | `complete-service` | Same + `durationSeconds` |
| `SERVICE_TOKEN_CANCELLED` | `cancel` | Same + `reason`, `fromStatus` |

**Frontend routes added**

| Route | Role | Page |
|-------|------|------|
| `/lab/queue` | `LAB_STAFF` | `ServiceQueueConsolePage` (serviceType `LABORATORY`) |
| `/pharmacy/queue` | `PHARMACY_STAFF` | `ServiceQueueConsolePage` (serviceType `PHARMACY`) |
| `/doctor/service-orders` | `DOCTOR` | `DoctorServiceOrdersPage` |
| `/patient/service-tokens` | `PATIENT` | `PatientServiceTokensPage` |
| `/service-display` | public | `ServiceQueueDisplayPage` |

New frontend files: `services/serviceQueueService.js`, `hooks/useServiceQueueLive.js`,
`utils/serviceQueueDisplay.js`, `components/ServiceSnapshotBoard.jsx`,
`pages/services/ServiceQueueConsolePage.jsx`, `pages/doctor/DoctorServiceOrdersPage.jsx`,
`pages/patient/PatientServiceTokensPage.jsx`, `pages/ServiceQueueDisplayPage.jsx`; edited:
`services/queueSocket.js` (shared STOMP helper + `serviceQueueTopic`),
`pages/PortalPlaceholderPage.jsx` (redirects to `roleHome`), `pages/NotificationsPage.jsx`
(`SERVICE` category), `pages/admin/AdminAuditPage.jsx` (7 quick actions),
`pages/LandingPage.jsx` (topnav link + Phase 8 note), `layouts/AppLayout.jsx`,
`utils/roleHome.js`, `App.jsx`.

**Phase 8 API documentation:** `docs/api-documentation/service-queues.md`.

---

## Phase 9 — Accessibility, analytics & administration (complete)

**Objective:** make MediQueue usable for a wider set of patients and give hospital administrators a
real operational dashboard — all conventional rule-based code on PostgreSQL with no AI/ML and no
third-party chart library.

**What was built**

1. **Multilingual interface (English / हिंदी / मराठी)** — `i18n/translations.js` holds three
   dictionaries and a `translate(language, key, vars)` helper with `{{var}}` interpolation.
   `PreferencesContext` (`mediqueue.preferences` in `localStorage`) persists the chosen language
   (`en` / `hi` / `mr`) and sets `<html lang>`. Translated surfaces: landing page, login, register,
   kiosk, public doctor & service displays, snapshot boards, skip link, and the signed-in shell
   (sidebar navigation, notifications link, log out, footer). Portal workspace page bodies, server
   messages, seeded names and date/number formatting remain in English/en-IN.
2. **Large-text accessibility mode** — `html.large-text` raises the root font-size to `118.75%`.
   Every size in `index.css` is `rem`-based, so the whole interface scales proportionally. Persisted
   with the other preferences.
3. **Voice announcements** — `useVoiceAnnouncement` uses the browser's Web Speech API
   (`window.speechSynthesis`, `en-IN` / `hi-IN` / `mr-IN`, rate 0.92) on `/queue-display` and
   `/service-display`. When enabled, each new or recalled token is announced once per call
   (`Token T 002. Please proceed to Dr. Vikram Mehta.` / `Token L 002. Please proceed to the
   Laboratory counter.`). The `tokenNumber|callCount` key dedupes repeated snapshot polls; enabling
   the toggle plays a short confirmation. Browsers without speech synthesis show a disabled toggle
   with a visible hint (no silent failure).
4. **Accessibility pass** — skip-to-content link (`SkipLink` → `#main-content`, `tabIndex={-1}` on
   every page's `<main>`), visible `:focus-visible` outlines, WCAG-AA eyebrow colour token
   (`--color-teal-text`), ARIA labels on icon-only controls and live regions (`aria-live` on called
   tiles and KPI grid, `aria-pressed` on toggles, `aria-expanded` on inline panels), expanded
   `prefers-reduced-motion` handling (spinner slowed, not removed), responsive toolbar/grid
   breakpoints. `AccessibilityControls` (language select, A+ large text, voice toggle) appears on
   public pages and in the portal topbar.
5. **Caregiver-assisted appointment booking** — patients can tick *Book with caregiver assistance*
   on the Find Care page and supply the caregiver's name (required when assisted), optional
   relationship and optional phone. Stored on `appointments` (`assisted_booking`, `caregiver_name`,
   `caregiver_relationship`, `caregiver_phone`) with DB CHECK constraints; returned on
   `AppointmentResponse`; shown as a *Caregiver-assisted booking* label on the patient's
   appointments page. Plain bookings are unaffected; reception bookings are always plain; the
   caregiver phone is never written to the audit trail.
6. **Admin analytics module** — `AnalyticsService.getOverview` computes rule-based aggregates
   directly from PostgreSQL (JPQL group-by queries + Java-side duration/hour bucketing):
   total registered patients, new patients in range, daily appointments, completed consultations,
   pending appointments, current queue size (doctor + service tokens active today), average waiting
   time, average consultation time, average service wait/service time, no-show rate, peak hospital
   hour, daily status series, department-wise patient counts, doctor workloads, hourly peak
   activity (appointments vs check-ins), branch-wise operational reports and service queue volumes.
   Every successful view writes an `ANALYTICS_VIEWED` audit row.
7. **Admin analytics UI** — `/admin/analytics` (`AdminAnalyticsPage`): date-range form (defaults to
   the last 7 days, Today / Last 7 days / Last 30 days presets, client-side validation mirroring the
   server), 9 KPI cards, stacked daily-appointments bars, grouped peak-hour bars, department
   horizontal bars, doctor workload table with inline bars, branch report cards and service queue
   table — all rendered with plain CSS flex/percent bars (no chart library).
8. **Automated tests** — 17 new tests across 3 new classes: `AnalyticsServiceTest` (7, Mockito),
   `AnalyticsIntegrationTest` (4, MockMvc on H2) and `CaregiverBookingIntegrationTest` (6, MockMvc
   on H2).

**Database changes (`database/schema.sql`, applied to `mediqueue_db`)**

| Table | Change |
|-------|--------|
| `appointments` | New columns `assisted_booking BOOLEAN NOT NULL DEFAULT FALSE`, `caregiver_name VARCHAR(120)`, `caregiver_relationship VARCHAR(60)`, `caregiver_phone VARCHAR(20)` |
| `appointments` | New constraint `chk_appointments_caregiver`: `assisted_booking = FALSE` or `caregiver_name` is non-blank after `btrim` |
| `appointments` | New constraint `chk_appointments_caregiver_phone`: `caregiver_phone IS NULL` or matches `^[0-9+() -]{7,20}$` |

The statements are idempotent (`ADD COLUMN IF NOT EXISTS`, `DROP CONSTRAINT IF EXISTS` +
`ADD CONSTRAINT`). No new tables and no `sample-data.sql` changes are required — the seeded
appointments default to `assisted_booking = FALSE` with `NULL` caregiver fields.

Apply and verify (PowerShell, from the `MediQueue` folder):

```powershell
$env:PGPASSWORD = "MediQueue@2026"
$psql = "C:\Program Files\PostgreSQL\16\bin\psql.exe"

# 1. Schema (idempotent; adds the 4 caregiver columns + 2 CHECK constraints to appointments)
& $psql -U mediqueue -h localhost -d mediqueue_db -v ON_ERROR_STOP=1 -f .\database\schema.sql

# 2. Verify columns and constraints
& $psql -U mediqueue -h localhost -d mediqueue_db -c "SELECT column_name, data_type, is_nullable, column_default FROM information_schema.columns WHERE table_name = 'appointments' AND column_name LIKE 'caregiver%' OR (table_name = 'appointments' AND column_name = 'assisted_booking') ORDER BY ordinal_position;"
& $psql -U mediqueue -h localhost -d mediqueue_db -c "SELECT conname FROM pg_constraint WHERE conrelid = 'appointments'::regclass AND conname LIKE 'chk_appointments_caregiver%' ORDER BY conname;"
& $psql -U mediqueue -h localhost -d mediqueue_db -c "SELECT id, status, assisted_booking, caregiver_name FROM appointments ORDER BY id;"
```

Expected: 4 columns (`assisted_booking` boolean NOT NULL default `false`, `caregiver_name`,
`caregiver_relationship`, `caregiver_phone`), 2 constraints (`chk_appointments_caregiver`,
`chk_appointments_caregiver_phone`) and the existing appointment rows with
`assisted_booking = false` and `caregiver_name = NULL`.

**REST API summary** (full reference with samples and metric formulas:
`docs/api-documentation/analytics-and-administration.md`)

| Method & path | Role | Purpose |
|---------------|------|---------|
| `GET /api/admin/analytics/overview?from=&to=` | ADMIN | Rule-based operational analytics for an inclusive date range (default: last 7 days ending today; max 366 days) |
| `POST /api/patients/me/appointments` | PATIENT | Now accepts `bookedForSomeoneElse`, `caregiverName`, `caregiverRelationship`, `caregiverPhone`; response includes `assistedBooking`, `caregiverName`, `caregiverRelationship`, `caregiverPhone` |
| `GET /api/patients/me/appointments` | PATIENT | Own appointment list includes the caregiver fields on every item |
| `POST /api/patients/me/appointments/{id}/reschedule` · `/cancel` | PATIENT | Caregiver details are preserved unchanged |

**Analytics metric definitions (all computed from PostgreSQL, no AI/ML, Redis not read)**

| Metric | Rule |
|--------|------|
| `totalRegisteredPatients` | Total rows in `patients` |
| `newPatientsInRange` | Patients created between `from 00:00` and `to + 1 day 00:00` (Asia/Kolkata) |
| `dailyAppointments` | Appointments with `appointment_date` in `[from, to]` (any status) |
| `completedConsultations` / `cancelledAppointments` / `noShowAppointments` | Appointments in range with status `COMPLETED` / `CANCELLED` / `NO_SHOW` |
| `pendingAppointments` | Appointments with status `BOOKED` and `appointment_date >= today` (independent of range) |
| `noShowRate` | `noShow / (completed + noShow) × 100`, 1 decimal, `0.0` when the denominator is 0 |
| `currentQueueSize` | `doctorQueueActiveToday + serviceQueueActiveToday` |
| `doctorQueueActiveToday` | Doctor tokens dated today in `WAITING` / `CHECKED_IN` / `IN_CONSULTATION` |
| `serviceQueueActiveToday` | Service tokens dated today in `WAITING` / `CALLED` / `IN_SERVICE` |
| `averageWaitingTimeMinutes` | Mean `consultationStartedAt − checkedInAt` over doctor tokens dated in range with both timestamps, 1 decimal |
| `averageConsultationMinutes` | Mean `consultationCompletedAt − consultationStartedAt` over doctor tokens dated in range, 1 decimal |
| `averageServiceWaitMinutes` | Mean `calledAt − createdAt` over service tokens dated in range that were called, 1 decimal |
| `averageServiceMinutes` | Mean `completedAt − serviceStartedAt` over completed service tokens dated in range, 1 decimal |
| `peakHour` | Hour `0–23` with the most appointment start times in range (earliest on ties); `null` when no appointments |
| `dailySeries` | One point per day in `[from, to]` (oldest first) with `total`, `completed`, `cancelled`, `noShow`, `booked` |
| `departmentWisePatients` | Per department: `appointmentCount`, `distinctPatients`, `completedCount` (appointments in range) |
| `doctorWorkloads` | Per doctor with activity: appointments/completed/no-show in range, tokens in range, tokens today, `activeInQueueToday`, `averageConsultationMinutes` |
| `peakHours` | Hours with at least one appointment start or check-in in range: `appointmentCount`, `checkInCount` |
| `branchReports` | Per branch: appointments/completed/cancelled/no-show in range, active tokens today, service tokens issued/completed in range, `averageWaitingTimeMinutes` |
| `serviceQueueVolumes` | Per counter with activity: issued/completed/skipped/cancelled in range, `activeToday`, `averageServiceMinutes` |

Validation: `from` after `to` → `400 The start date must be on or before the end date.`; range
longer than 366 days → `400 The report range can span at most 366 days.`; malformed dates → `400`
type-mismatch error. Rejected calls write no audit row. Successful calls write
`ANALYTICS_VIEWED` with entityType `ANALYTICS`, entityId `<from>..<to>` and details
`{from, to, dailyAppointments, completedConsultations, pendingAppointments, currentQueueSize}`.

**Caregiver-assisted booking rules**

- A booking is *assisted* when `bookedForSomeoneElse = true` or any caregiver field is non-blank
  after trimming; a trimmed `caregiverName` (≤ 120 chars) is then required
  (`400 Caregiver name is required for caregiver-assisted booking.`).
- `caregiverRelationship` ≤ 60 chars; `caregiverPhone` must match `^[0-9+() -]{7,20}$`
  (`400 Caregiver phone must be 7-20 characters using digits, spaces, +, -, or parentheses.`).
- Plain bookings store `assistedBooking = false` and `NULL` caregiver fields. Reception bookings
  are always plain.
- Audit details for bookings include `bookedBy` (`PATIENT`/`RECEPTIONIST`), `assistedBooking`,
  and for assisted bookings `caregiverName` and optional `caregiverRelationship` — **never**
  `caregiverPhone`.

**Accessibility & multilingual guide**

| Feature | Where | Behaviour |
|---------|-------|-----------|
| Language select (English / हिंदी / मराठी) | Landing, login, register, kiosk, public displays, signed-in topbar | Persisted in `localStorage` `mediqueue.preferences`; updates `<html lang>`; all translated surfaces switch immediately |
| Large text (`A+`) | Same toolbar | Toggles `html.large-text` → root font-size `118.75%`; persisted |
| Voice announcements | `/queue-display`, `/service-display` | Toggle in the display toolbar; speaks token + destination once per new call/recall in the selected language via Web Speech API; disabled with hint if unsupported |
| Skip link | Every page | First focusable element; jumps to `#main-content` |
| Reduced motion | CSS | `prefers-reduced-motion: reduce` disables animations/transitions; spinner slows instead of disappearing |
| Focus visibility | CSS | `:focus-visible` outline on all interactive controls; `[tabindex='-1']` mains don't show a ring |
| Contrast | CSS | `--color-teal-text: #0a7268` for eyebrow labels (WCAG AA on white) |

**Frontend routes added**

| Route | Role | Page |
|-------|------|------|
| `/admin/analytics` | `ADMIN` | `AdminAnalyticsPage` (KPI dashboard, charts, range filter) |

New frontend files: `i18n/translations.js`, `context/PreferencesContext.jsx`,
`hooks/useVoiceAnnouncement.js`, `components/SkipLink.jsx`,
`components/AccessibilityControls.jsx`, `pages/admin/AdminAnalyticsPage.jsx`; edited:
`main.jsx` (wraps `<App/>` in `PreferencesProvider`), `App.jsx` (route), `index.css` (Phase 9
accessibility, caregiver and analytics styles + `prefers-reduced-motion`), `layouts/AppLayout.jsx`,
`pages/LandingPage.jsx`, `pages/LoginPage.jsx`, `pages/RegisterPage.jsx`, `pages/KioskPage.jsx`,
`pages/QueueDisplayPage.jsx`, `pages/ServiceQueueDisplayPage.jsx`,
`components/QueueSnapshotBoard.jsx`, `components/ServiceSnapshotBoard.jsx`,
`pages/patient/FindCarePage.jsx` (caregiver form), `pages/patient/PatientAppointmentsPage.jsx`
(caregiver label), `pages/admin/AdminAuditPage.jsx` (`ANALYTICS_VIEWED` quick action),
`services/adminService.js` (`fetchAnalyticsOverview`).

New backend files: `entity/Appointment.java` (4 new columns/getters/setters),
`dto/AppointmentBookRequest.java` (caregiver fields), `dto/AppointmentResponse.java` (caregiver
fields), `service/AppointmentService.java` (caregiver resolution + audit), repository additions
(`AppointmentRepository`, `QueueTokenRepository`, `ServiceTokenRepository`, `CheckInRepository`,
`PatientRepository`, `DoctorRepository`), `dto/Analytics*.java` (7 DTO records),
`service/AnalyticsService.java`, `controller/AdminAnalyticsController.java`,
`service/AnalyticsServiceTest.java`, `AnalyticsIntegrationTest.java`,
`CaregiverBookingIntegrationTest.java`, `database/schema.sql` (Phase 9 section).

**Phase 9 API documentation:** `docs/api-documentation/analytics-and-administration.md`.

---

## Setup and run — Windows PowerShell

Open **three PowerShell terminals** in `C:\Users\manoh\Documents\Qoder\2026-12-15\669be0ce\MediQueue`.

### Terminal 1 — Redis (token denylist + future queue coordination)

```powershell
cd .\tools\redis
.\redis-server.exe redis.mediqueue.conf
```

Expected: Redis banner with `Ready to accept connections` on port 6379. Keep it running.
Verify from another terminal: `.\tools\redis\redis-cli.exe ping` → `PONG`.

> Start Redis from its own folder (relative config path). Windows Redis 5 prints an absolute
> config path with backslashes in `INFO`, which breaks Spring's built-in Actuator Redis health
> parser; because of that `management.health.redis.enabled=false` is set and `/api/health` probes
> Redis directly with `PING`.

### Terminal 2 — PostgreSQL (only needed to recreate the database or change the app password)

```powershell
.\database\setup-database.ps1 -ApplySchema
```

- Prompts securely for the `postgres` superuser password and a password for the `mediqueue` role.
- Safe to re-run (idempotent). If PowerShell blocks scripts, run:
  `powershell -ExecutionPolicy Bypass -File .\database\setup-database.ps1 -ApplySchema`
- Then apply the demo accounts once: `sample-data.sql` as shown above.

### Terminal 3 — Backend (Spring Boot, port 8080)

```powershell
cd .\backend
$env:DB_PASSWORD = "MediQueue@2026"
$env:JWT_SECRET = -join ((48..57) + (65..90) + (97..122) | Get-Random -Count 48 | ForEach-Object { [char]$_ })
.\mvnw.cmd spring-boot:run
```

Expected: `Started MediQueueApplication ... Tomcat started on port 8080`.
`JWT_SECRET` is mandatory from Phase 2 onward — the backend refuses to start if it is blank or
shorter than 32 characters. Generate it once per session as shown (or store it in a local `.env`
outside version control).

Alternative (packaged JAR):

```powershell
.\mvnw.cmd clean package -DskipTests
java -jar target\mediqueue-1.0.0.jar
```

> Stop the running backend before `clean package`; on Windows the running process locks the JAR.

### Terminal 4 — Frontend (Vite, port 5173)

```powershell
cd .\frontend
npm install
npm run dev
```

Expected: `VITE v8.x ready` and `Local: http://localhost:5173/`.

### Environment variables (backend)

| Variable | Default | Purpose |
|----------|---------|---------|
| `SERVER_PORT` | `8080` | Backend HTTP port |
| `DB_HOST` / `DB_PORT` / `DB_NAME` | `localhost` / `5432` / `mediqueue_db` | PostgreSQL location |
| `DB_USERNAME` / `DB_PASSWORD` | `mediqueue` / *(empty — must set)* | PostgreSQL credentials |
| `REDIS_HOST` / `REDIS_PORT` | `localhost` / `6379` | Redis location |
| `JWT_SECRET` | *(empty — must set, ≥ 32 chars)* | HS256 signing key |
| `JWT_EXPIRATION_MS` | `900000` | Access-token lifetime (15 minutes) |
| `JWT_ISSUER` | `mediqueue` | Token issuer claim verified on every request |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Comma-separated allowed origins |
| `REDIS_HEALTH_TIMEOUT_MS` | `1500` | Health-check Redis timeout |
| `QR_SIGNING_KEY` | *(empty — falls back to `JWT_SECRET`)* | Dedicated HMAC base key for QR codes (effective key must be ≥ 32 chars or startup fails) |
| `QUEUE_REDIS_BROADCAST_ENABLED` | `true` | Publishes doctor-queue and service-queue snapshots through Redis pub/sub (channels `mediqueue:queue:updates` and `mediqueue:service-queue:updates`) with an instance-local STOMP relay; `false` delivers locally without Redis |

Frontend: copy `frontend\.env.example` to `frontend\.env` if you need to override `VITE_API_BASE_URL`
(default `/api` goes through the Vite proxy to `http://localhost:8080`). The WebSocket URL is derived
from the page origin as `ws(s)://<host>/ws` (proxied by Vite to `ws://localhost:8080`); set
`VITE_WS_URL` only when the backend WebSocket is hosted elsewhere.

---

## How to verify — Phase 1

```powershell
Invoke-RestMethod http://localhost:8080/api/health | ConvertTo-Json -Depth 5
```

Expected (HTTP 200): `status: "UP"`, `components.database.status: "UP"`,
`components.redis.status: "UP"`. Database down → HTTP 503 `DOWN`; Redis down → HTTP 200
`DEGRADED` with `components.redis.status: "DOWN"`.

Open `http://localhost:5173/` — the landing page shows the **System connectivity** card with
Backend API, PostgreSQL and Redis rows all `UP`, plus **Sign in** / **Register** buttons.

## How to verify — Phase 2

### 1. Register, login and use the patient portal (browser)

1. Open `http://localhost:5173/` → **Register** → create an account (e.g. your own fictional name).
2. You are signed in automatically and land on `/patient` — the dashboard shows your live profile.
3. **My Profile** → edit details, **Save changes**, then change your password and sign in again
   with the new password.
4. Visit `http://localhost:5173/admin/users` as the patient → you are redirected to `/forbidden`.
5. Click **Log out**, then sign in as `admin@mediqueue.test` / `Admin@1234`.
6. As administrator, `/admin/users` lists all accounts: filter by role, search by name/email,
   create a staff account, disable/enable it (your own row cannot be disabled).
7. `/admin/audit-logs` shows `USER_REGISTERED`, `LOGIN_SUCCESS`, `LOGIN_FAILED`, `LOGOUT`,
   `STAFF_CREATED`, `USER_STATUS_CHANGED`, `PROFILE_UPDATED`, `PASSWORD_CHANGED` events.
8. Sign in as `ravi.reception@mediqueue.test` / `Staff@1234` → you land on the Reception portal
   placeholder; admin and patient pages are blocked.

### 2. API smoke test (PowerShell)

```powershell
$body = @{ fullName = "Test Patient"; email = "test.patient@example.com"; phone = "9876501234"; password = "Patient123" } | ConvertTo-Json
$reg = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/auth/register -ContentType "application/json" -Body $body
$token = $reg.accessToken

Invoke-RestMethod -Uri http://localhost:8080/api/auth/me -Headers @{ Authorization = "Bearer $token" }
Invoke-RestMethod -Uri http://localhost:8080/api/patients/me -Headers @{ Authorization = "Bearer $token" }

# Logout revokes the token (Redis denylist)
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/auth/logout -Headers @{ Authorization = "Bearer $token" }
# Next call must return 401
try { Invoke-RestMethod -Uri http://localhost:8080/api/auth/me -Headers @{ Authorization = "Bearer $token" } } catch { $_.Exception.Response.StatusCode.value__ }

# Admin login + user listing
$admin = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/auth/login -ContentType "application/json" -Body (@{ email = "admin@mediqueue.test"; password = "Admin@1234" } | ConvertTo-Json)
Invoke-RestMethod -Uri "http://localhost:8080/api/admin/users?role=RECEPTIONIST" -Headers @{ Authorization = "Bearer $($admin.accessToken)" }
```

Expected: register 201 with `accessToken`; `/api/auth/me` and `/api/patients/me` 200; logout 200;
next `/api/auth/me` **401**; admin listing 200. Missing/invalid token on a protected route → 401
JSON; wrong role → 403 JSON.

## How to verify — Phase 3

### 1. Find Care as a patient (browser)

1. Sign in as `asha.rao@example.com` / `Patient@1234` and open **Find Care** in the sidebar.
2. Choose **Sunrise Multispeciality Hospital (SUNRISE)** → **Kothrud Main Branch (KOTHRUD)** →
   **Cardiology (CARDIO)**. One doctor card appears: Dr. Vikram Mehta (₹800.00 · 20 min).
3. Click the card — the detail panel shows fee, duration, experience, qualification, registration
   number and the weekly schedule (Monday 09:00–13:00 and 16:00–19:00, 20 min slots, 12 and 9
   tokens).
4. Visit `/admin/doctors` while signed in as the patient → redirected to `/forbidden`.

### 2. Admin care-network management (browser)

1. Sign in as `admin@mediqueue.test` / `Admin@1234`.
2. **Hospitals & Branches** — see SUNRISE (2 branches) and RIVERSIDE (1 branch); add a hospital,
   then add a branch under it; Edit and Disable/Enable work and are audited.
3. **Departments** — choose a branch from the dropdown; its departments and doctor counts load.
   Add a department, edit it, disable it — a disabled department disappears from Find Care.
4. **Doctors & Schedules** — search (`cardio` finds Dr. Mehta), filter by department, page through
   results. Click **8 schedules** on Dr. Mehta to open the schedules panel; add/edit/delete a slot.
   Try adding an overlapping slot on the same day → validation message about the overlap.
5. **Add doctor** — creates a DOCTOR login + profile in one step; the new doctor can sign in
   immediately. **Disable** blocks their login and hides them from Find Care; **Remove** asks for
   an inline confirmation and deletes the doctor, schedules and login account.
6. **Audit Trail** — filter by `DOCTOR_CREATED`, `SCHEDULE_CREATED`, `DOCTOR_REMOVED`, etc.

### 3. API smoke test (PowerShell)

```powershell
$admin = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/auth/login -ContentType "application/json" -Body (@{ email = "admin@mediqueue.test"; password = "Admin@1234" } | ConvertTo-Json)
$h = @{ Authorization = "Bearer $($admin.accessToken)" }

Invoke-RestMethod -Uri http://localhost:8080/api/admin/hospitals -Headers $h
Invoke-RestMethod -Uri "http://localhost:8080/api/admin/doctors?query=cardio" -Headers $h
Invoke-RestMethod -Uri http://localhost:8080/api/admin/doctors/4/schedules -Headers $h

# Try an overlapping schedule on Dr. Mehta (doctor id 4) -> 400 with overlap message
$body = @{ dayOfWeek = 1; startTime = "12:00"; endTime = "14:00"; slotDurationMinutes = 20; maxTokens = 5 } | ConvertTo-Json
try { Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/admin/doctors/4/schedules -Headers $h -ContentType "application/json" -Body $body } catch { $_.ErrorDetails.Message }

# Catalog as a patient
$pat = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/auth/login -ContentType "application/json" -Body (@{ email = "asha.rao@example.com"; password = "Patient@1234" } | ConvertTo-Json)
Invoke-RestMethod -Uri http://localhost:8080/api/catalog/hospitals -Headers @{ Authorization = "Bearer $($pat.accessToken)" }
```

Expected: hospitals list has 2 items; `query=cardio` returns Dr. Vikram Mehta; schedules list has 8
items with correct `09:00:00` times and `slotsPerDay` 12/9; overlap attempt returns 400
`This schedule overlaps an existing schedule on Monday (...)`; patient catalog returns enabled
hospitals; the same admin URL with the patient token returns 403.

## How to verify — Phase 4

> Open the app at `http://localhost:5173` (not `http://127.0.0.1:5173`) — the backend CORS
> allow-list defaults to `http://localhost:5173`.

### 1. Patient: book, reschedule and cancel (browser)

1. Sign in as `asha.rao@example.com` / `Patient@1234` and open **Find Care**.
2. Choose Sunrise → Kothrud Main Branch → Cardiology → click **Dr. Vikram Mehta**.
3. In **Book an appointment**, pick a Monday within the next 60 days. The slot grid shows
   `09:00` as Booked (seeded visit) and the rest Available (or Past for today's earlier hours).
4. Click an available slot, type a reason (the `n / 500 characters` counter updates), then
   **Book appointment** — a success alert appears and the slot flips to Booked.
5. Open **My Appointments**: the new visit is listed under **Upcoming**. Use **Reschedule** →
   choose a new date/slot → confirm with the `Move to ...` button; the card updates.
6. Use **Cancel** → enter a reason → **Confirm cancellation**; the card moves out of Upcoming and
   appears under **All / Past** with a `CANCELLED` pill and `Cancelled: <reason>`.
7. Past booked visits show "Past booked visit — contact reception to update it." instead of the
   buttons.

### 2. Doctor: complete or mark no-show (browser)

1. Sign in as `dr.vikram.mehta@mediqueue.test` / `Doctor@1234` (or Dr. Arjun Nair /
   `dr.arjun.nair@mediqueue.test`) — you land on **My Appointments**.
2. **Upcoming** lists today's and future visits; **Past** lists completed/no-show/cancelled ones.
   Filters: date, status, **Reset filters**.
3. For a visit dated today, click **Mark completed** or **No-show**, then the inline **Confirm**
   button; a success notice appears and the row leaves Upcoming. Future rows show
   "Upcoming — mark on the day" (no buttons).
4. Doctors only see their own appointments; another doctor's id returns 404 via the API.

### 3. Reception: book for a patient and manage visits (browser)

1. Sign in as `ravi.reception@mediqueue.test` / `Staff@1234` — you land on **Appointments**.
2. **Find a patient**: type `Asha` (or a phone number) → **Search patients** → select Asha Rao.
3. Choose hospital → branch → department → doctor (options cascade from the live catalog), pick a
   date and an available slot, add an optional reason → **Book for Asha Rao**. The success alert
   confirms the booking and the visit appears in the list below.
4. In the list, switch scope **Upcoming / Past / All**, filter by patient, doctor, date, status
   or text query. Row actions on booked rows: **Completed** / **No-show** (today or earlier),
   **Reschedule** (today or later), **Cancel** (any date). Each opens an inline panel with a
   two-step confirm; success notices appear above the table and rows update.
5. Cancelled rows show the `CANCELLED` pill and the recorded reason.

### 4. Admin audit trail (browser)

Sign in as `admin@mediqueue.test` / `Admin@1234` → **Audit Trail** → the Action dropdown now
includes `APPOINTMENT_BOOKED`, `APPOINTMENT_RESCHEDULED`, `APPOINTMENT_CANCELLED`,
`APPOINTMENT_COMPLETED`, `APPOINTMENT_NO_SHOW`. Each row shows the actor, `APPOINTMENT #id` and
JSON details.

### 5. API smoke test (PowerShell)

See the ready-to-paste script at the end of `docs/api-documentation/appointments.md`
(slot lookup → book → duplicate booking returns 409 → cancel frees the slot).

Live verification performed for Phase 4 (services running locally): a 77-check API script passed
(and two checks were re-verified manually with corrected expectations), covering health, slot
generation (bookable/past/beyond-horizon/today/404), booking and capacity drop, 409 conflicts
(same slot, other patient, patient overlap), cross-doctor and validation 400s, reschedule
conflict/self-overlap/success/ownership 404, patient lists, scope validation, cancel and slot
release, the full RBAC matrix (401/403), reception lookup/booking/cancel/reschedule/status, doctor
workflows (future 400, invalid status 400, COMPLETED, NO_SHOW, double update 400) and audit rows.
The UI was verified in a browser for: patient Find Care booking, My Appointments
reschedule/cancel, doctor Mehta/Nair workflows, and reception lookup/cascade/book plus cancel,
completed, no-show and reschedule row actions.

## How to verify — Phase 5

> Check-in only works on a token's `tokenDate`. The seeded waiting token is dated **next Monday**,
> so kiosk/reception check-in on the seed token shows the "Check-in opens on …" message. To test
> check-in end to end, book a slot **today** with a doctor who still has consultation hours left
> today (for example Dr. Arjun Nair on a Tuesday afternoon), then use that token's QR.

### 1. Patient: open My Tokens and show the QR pass (browser)

1. Sign in as `asha.rao@example.com` / `Patient@1234` → sidebar **My Tokens**.
2. Scope tabs **Upcoming / Past / All**; the seeded `WAITING` token (next Monday, Dr. Vikram Mehta)
   and the seeded `COMPLETED` token (last Monday) are listed.
3. Click **Show QR** on the waiting token — the **Token pass** card shows the token number, status
   pill, a 320×320 QR image, the check-in-window hint, and a collapsible *Demo: text payload
   encoded in this QR* with the signed `MQ1.…` payload.
4. Click **Details** on the completed token — no QR is shown; instead the check-in record appears
   (method `Reception QR scan`, time, staff name).
5. Book a slot for **today** from **Find Care** (or use the API below). Reload **My Tokens** — a
   new token for today appears as `WAITING` with its own QR pass.

### 2. Kiosk: self-service check-in without signing in (browser)

1. Open `http://localhost:5173/kiosk` (or use **Kiosk check-in** on the landing page). No sign-in
   is required.
2. Paste the `MQ1.…` payload of today's waiting token into **Token QR payload** → **Check in**.
3. The confirmation screen shows **Check-in confirmed**, the large token number (e.g. `T-001`),
   doctor, department, branch, hospital, date and check-in time — and **no patient name, phone
   or id**.
4. Click **Check in next patient** and paste the same payload again → error
   `This token has already been checked in.` (reuse blocked). A tampered/garbage payload shows
   `This QR code is not valid for MediQueue.`

### 3. Reception: QR verify, manual check-in, walk-in and register (browser)

1. Sign in as `ravi.reception@mediqueue.test` / `Staff@1234` → sidebar **Check-in & Tokens**.
2. **Verify QR check-in**: paste a waiting token's payload → **Verify QR and check in**; the result
   panel shows token, patient, doctor, location, method `Reception QR scan` and the success
   message. Re-scanning the same payload → error.
3. **Manual check-in**: in the **Token register** find a `WAITING` token dated today → **Check in**
   → inline confirmation *Confirm check-in for T-00x* → notice
   `Token T-00x checked in manually.` and the row flips to `CHECKED IN`.
4. **Walk-in token**: under **Issue walk-in token**, search `Asha` → select the patient → choose
   hospital → branch → department → doctor → **Issue walk-in token**. A result panel shows the
   new token number, `CHECKED IN`, `Walk-in` and the doctor; walk-in tokens have no QR.
5. Filter the register by **DATE**, **STATUS**, **SOURCE** and **SEARCH**; click **Details** on a
   checked-in token to see the check-in record (method, time, recorded by) — the QR panel is
   replaced by "This token has already been checked in. The QR code cannot be reused."
6. Changing an appointment's status (doctor **Completed**, reception **No-show**) updates its
   token: the register shows `COMPLETED — Appointment completed` or `NO-SHOW — Appointment marked
   no-show`. Rescheduling or cancelling a booked appointment cancels its token (`CANCELLED`).

### 4. Admin audit trail (browser)

Sign in as `admin@mediqueue.test` / `Admin@1234` → **Audit Trail** → the Action dropdown now
includes `TOKEN_ISSUED`, `TOKEN_CANCELLED`, `TOKEN_CHECKED_IN`, `TOKEN_STATUS_UPDATED`. Kiosk
check-ins appear with an em dash actor (anonymous) and `"method":"KIOSK_QR"` in the details.

### 5. API smoke test (PowerShell)

See the ready-to-paste script at the end of `docs/api-documentation/tokens-and-checkin.md`
(patient tokens + QR detail → kiosk check-in → reuse 409 → tampered QR 400 → walk-in token →
manual check-in).

Live verification performed for Phase 5 (services running locally): a 56-check API script passed
56/56, covering seeded tokens and scopes, QR pass rendering, reception register filters, future-token
window rejection at the kiosk, garbage/tampered QR rejection, same-day booking with automatic
`T-001`/`T-002` issuance, public kiosk check-in with anonymous response (no patient identity in the
body), kiosk and reception QR reuse 409, patient/reception token detail after check-in, manual
check-in + repeat 409, walk-in token issuance + source filter + unknown patient 404 + validation
400, reschedule/cancel token sync with a cancelled QR refused, appointment COMPLETED / NO_SHOW
token sync, the full RBAC matrix (401/403) and admin audit rows for all four `TOKEN_*` actions.
The UI was verified in a browser for: landing page Phase 5 note and kiosk link, patient **My
Tokens** (list, scopes, QR pass image and payload), public `/kiosk` (check-in result screen with no
patient identity, reset, reuse error), and reception **Check-in & Tokens** (manual check-in
confirmation, walk-in cascade and result panel, invalid QR error, token detail with check-in
record). Test data created during verification was removed afterwards, restoring the seed state
(2 appointments, 2 tokens, 1 check-in, audit log max id 152).

---

## How to verify — Phase 6

> Queue actions (call, recall, skip, start, complete) work only on **today's** queue in the server
> clock. Walk-in tokens can be issued on any day the doctor has consultation hours (for example
> **Dr. Vikram Mehta**, Cardiology, Tuesdays 09:00–13:00, 20-minute consultations). To watch two
> patients in one live queue, issue a walk-in token for Asha Rao and for a second fictional patient
> (register one from `/register`, or pick any other seeded patient).

### 1. Reception: issue walk-in tokens and manage queues (browser)

1. Sign in as `ravi.reception@mediqueue.test` / `Staff@1234` → **Check-in & Tokens** → **Issue
   walk-in token** → search `Asha` → select the patient → Cardiology → Dr. Vikram Mehta → **Issue
   walk-in token**. Repeat for a second patient.
2. Sidebar **Live Queues** → the **Queue board** lists every visible doctor with *Now serving*,
   *Called*, *Waiting*, *Not checked in*, *Completed*, and a **Live** badge in the header. Click
   **Open queue** on Dr. Vikram Mehta — the panel shows the doctor's **Counter actions** (*Call
   next patient*, *Recall called patient*, *Skip called patient*), current tokens, the **Live
   board**, and the **Waiting queue** with patient details.
3. **Call next patient** → notice `Called token T-00x (…).` — **Recall called patient** → notice
   `Recalled token T-00x for Dr. Vikram Mehta — call #2.` and the board shows
   `Recalled · call #2` — **Skip called patient** → optional reason (blank uses the default
   `Patient did not respond when called`) → **Skip T-00x** → notice
   `Skipped the called patient for Dr. Vikram Mehta. The queue is released.`
4. Editing the reason before skipping is validated: over 200 characters is rejected with
   `Reason must be at most 200 characters.`

### 2. Doctor: live queue console (browser)

1. Sign in as `dr.vikram.mehta@mediqueue.test` / `Doctor@1234` → sidebar **Live Queue**. The header
   card shows doctor, date, location, `20 min` average consultation and the **Live** badge.
2. While a token is waiting, only **Call next patient** is enabled. Click it → notice
   `Called token T-00x (…).`; now **Recall called patient**, **Skip called patient** and **Start
   consultation** are enabled.
3. **Start consultation** → notice `Consultation started for token T-00x (…).`; only **Complete
   consultation** is enabled. **Complete consultation** → notice
   `Consultation completed for token T-00x (…).`; the token moves to **Recently closed**
   (`COMPLETED — Consultation completed`) and the **Recent activity** feed lists every step with
   actor role.
4. **Skip called patient** opens an inline form (`#skip-reason`, optional, max 200 characters)
   with **Skip T-00x** / **Cancel**.
5. Change the date picker to another day → info alert *"Queue actions such as calling, skipping and
   completing consultations are available only for today's queue"* and all five buttons are
   disabled. The seeded waiting token on 21 Dec 2026 appears in **Not checked in yet**.
6. Leave the page open while reception issues another walk-in token — the board, waiting table and
   enabled buttons update without refreshing.

### 3. Patient: live position in My Tokens (browser)

1. Sign in as `asha.rao@example.com` / `Patient@1234` → **My Tokens** → **Details** on today's
   checked-in token (Upcoming scope).
2. The **Live queue** panel shows a **Live** badge, the position label, **Your token**,
   **Patients ahead**, **Estimated wait**, **Now serving** / **Called now** tiles and **Waiting
   next** chips with the patient's own token highlighted. Wait times use the doctor's usual
   consultation length (20 minutes for Dr. Mehta), so one patient ahead ≈ `20 min`.
3. Keep the page open; in another window have the doctor call, start and complete the token — the
   panel updates without refreshing: *"You are next in line."* → *"Your token has been called.
   Please proceed to the doctor's room."* → *"You are with the doctor now."* → *"Consultation
   completed."* A skipped token shows *"This token was skipped."*
4. The future-dated seeded token (21 Dec 2026) shows a date pill instead of the Live badge and
   *"Live queue tracking opens on 21 Dec 2026. Check in on that day to join the live queue."*

### 4. Public waiting-room display (browser, no sign-in)

1. Open `http://localhost:5173/queue-display` (or **Live queue display** on the landing page) and
   pick a doctor in the **Doctor** dropdown (`#display-doctor`, or pass `?doctorId=4`).
2. The header shows the **Live** badge and meta `Updated … · streaming live over WebSocket`; the
   large board shows **Now serving**, **Called**, **Waiting next** token chips, the counters and
   the last event — token numbers only, no patient identity.
3. Keep the display open while the doctor or reception acts: the board changes immediately without
   refreshing. If the WebSocket drops, the badge switches to `Reconnecting…` and the page falls
   back to 10-second polling (`refreshing every 10 seconds`).

### 5. Admin audit trail (browser)

Sign in as `admin@mediqueue.test` / `Admin@1234` → **Audit Trail** → the Action dropdown now
includes `QUEUE_TOKEN_CALLED`, `QUEUE_TOKEN_RECALLED`, `QUEUE_TOKEN_SKIPPED`,
`CONSULTATION_STARTED`, `CONSULTATION_COMPLETED` (plus the existing actions). Rows show the actor
email (doctor or receptionist), entity `QUEUE_TOKEN #id`, client IP and JSON details such as
`{"tokenNumber":"T-001","callCount":2,…}` or `{"tokenNumber":"T-002","reason":"…",…}`.

### 6. API and WebSocket smoke test (PowerShell)

See the ready-to-paste script at the end of `docs/api-documentation/realtime-queue.md` (doctor,
reception and patient logins → reception walk-in tokens → doctor queue view → call-next → recall →
patient position → start/complete consultation → reception board). To also watch the WebSocket
channel, open the public display page in a browser while the script runs — the board updates after
every action.

Live verification performed for Phase 6 (services running locally: Redis, Spring Boot on 8080,
Vite on 5173, real clock Tuesday 15 December 2026): a 93-check API + WebSocket script passed
**91/93**; the 2 non-passing checks were script expectations, not backend defects — the script's
expected key order for `QueueBoardItem` was mis-sorted (`callCount` sorts before `called`). Demo
snapshots re-checked with the corrected order in every state (waiting, called, in consultation,
completed) had exact keys (`queue`, `called`, `nowServing` items = `tokenNumber`, `sequenceNumber`,
`called`, `calledAt`, `callCount`; `lastEvent` = `id`, `eventType`, `tokenNumber`, `createdAt`), no
patient identity and no free-text skip reason. Verified: 12 RBAC checks (401/403 across doctor,
reception, patient, lab and admin endpoints), anonymous kiosk doctors list and snapshot
(`GET /api/kiosk/queue/4`), registration of a temporary fictional second patient, two walk-in
tokens `T-001`/`T-002`, STOMP subscribers with the doctor JWT via the Vite `/ws` proxy and
anonymous direct to the backend, rejection of a bad-JWT `CONNECT`
(`Invalid or expired token for WebSocket connection.`) and of a non-queue `SUBSCRIBE`
(`Subscription to destination '/topic/admin/audit' is not allowed.`), live delivery of every
transition over WebSocket (Redis relay), doctor `call-next`/`recall`/`start-consultation`/
`complete-consultation`, patient views (called *"Your token has been called. Please proceed to the
doctor's room."*, waiting *"1 patient ahead of you."* at `20 min`, in consultation *"You are with
the doctor now."*, next *"You are next in line."*, completed *"Consultation completed."*, skipped
*"This token was skipped."*, foreign token 404, future token *"Live queue tracking opens on 21 Dec
2026…"*), reception board + `call-next`/`recall`/`skip` with a custom reason, doctor skip with a
blank reason (default `Patient did not respond when called`), all five empty-queue 400 messages,
two 409 conflict paths, unknown doctor 404, over-long skip reason 400 with `fieldErrors.reason`,
read-only future dates (all capability flags `false`), a concurrent `call-next` race (one `200`,
one `409`), and admin audit filters returning 4 `QUEUE_TOKEN_CALLED`, 2 `QUEUE_TOKEN_RECALLED`,
3 `QUEUE_TOKEN_SKIPPED`, 1 `CONSULTATION_STARTED`, 1 `CONSULTATION_COMPLETED`. Redis showed the
latest key `mediqueue:queue:latest:4:2026-12-15` with a TTL of 873 s (15-minute TTL) and
`PUBSUB NUMSUB mediqueue:queue:updates` = 1; PostgreSQL recorded 16 `queue_events` rows for the
same actions. The UI was verified in a browser with zero console errors: landing-page Phase 6 note
and **Live queue display** link; public `/queue-display?doctorId=4` (**Live** badge, *streaming
live over WebSocket*, doctor dropdown with 5 doctors, board updates pushed to the open page without
reload); doctor **Live Queue** (Live badge, capability-driven buttons, call → start → complete,
inline skip form with reason, queue auto-refresh when reception issued a walk-in token via the
API, read-only future date with info alert); patient **My Tokens** (live panel *"You are next in
line."* updating to *"Your token has been called…"* without refresh, future token date pill);
reception **Live Queues** (doctor board table, open queue, recall → `call #2`, skip with custom
reason, live board update); admin **Audit Trail** (29 action options including the five Phase 6
actions, `QUEUE_TOKEN_SKIPPED` filter showing 6 events with actor emails and JSON details). Test
data created during verification (temporary patient, 9 walk-in tokens, check-ins, 24 queue events,
65 audit rows) was removed afterwards, restoring the seed state (2 appointments, 2 tokens, 1
check-in, 0 queue events, 89 audit rows with max id 152, sequences reset to match, Redis keys
deleted).

---

## How to verify — Phase 7

> Notifications are generated from real actions. Because they are persisted and deduped, you can
> repeat a flow as long as you use a fresh token/appointment or a fresh account (a new registration
> always receives a `WELCOME` notification). Scenario for a quick demo on the seeded data: sign in
> as the patient in one browser window and as reception or the doctor in another; keep both open.

### 1. Patient: notification centre and unread badge (browser)

1. Sign in as `asha.rao@example.com` / `Patient@1234` → the sidebar shows a **Notifications** link
   and the topbar shows a bell link; both display an unread count badge when there are unread
   notifications.
2. Open **Notifications** — the header card shows the unread summary and a **Mark all as read**
   button; the filter offers **All** and **Unread (n)**. Each item shows a category pill, the
   notification type chip, timestamp, title, message and read state.
3. Click **Mark as read** on one item → success notice `Marked “…” as read.`, the unread highlight
   and dot disappear, the badge count drops by one; click again is not offered (already read).
4. Click **Open** on a notification with a link (e.g. an appointment confirmation) → the app
   navigates to `/patient/appointments` (or `/patient/tokens`) and the item is marked read.
5. Click **Mark all as read** → notice `Marked n notification(s) as read.` (or `All notifications
   were already read.`), badge disappears from sidebar and topbar.
6. With the filter on **Unread** and nothing left, the empty state reads
   *"No unread notifications. You are all caught up."* A brand-new patient account sees
   *"No notifications yet. …"* before their first action.

### 2. Reception and doctor: badges and fan-out (browser)

1. Sign in as `ravi.reception@mediqueue.test` / `Staff@1234` → **Notifications** is in the sidebar
   with the unread badge. When a patient cancels an appointment, reception receives
   `APPOINTMENT_CANCELLED` (*Appointment slot released*); when a patient checks in at the kiosk,
   reception receives `KIOSK_CHECK_IN` (*Kiosk check-in*).
2. Sign in as `dr.vikram.mehta@mediqueue.test` / `Doctor@1234` → when a patient books with the
   doctor, the doctor receives `APPOINTMENT_BOOKED` (*New appointment booked*); a reschedule sends
   `APPOINTMENT_RESCHEDULED`; a patient cancellation sends `APPOINTMENT_CANCELLED` with
   `… by the patient`.
3. Every other portal (ADMIN, LAB_STAFF, PHARMACY_STAFF) shows the same **Notifications** link and
   `/notifications` page; each account sees only its own inbox.

### 3. Queue, token and reminder notifications (browser + API)

1. Book an appointment for today with Dr. Vikram Mehta for the patient → patient receives
   `APPOINTMENT_BOOKED` (message names the issued token) and the doctor receives
   `APPOINTMENT_BOOKED`.
2. Have the patient check in (kiosk or **My Tokens** → QR / reception manual check-in) → patient
   receives `TOKEN_CHECKED_IN`; the next waiting patient receives `QUEUE_NEAR_TURN` (*You are next
   in line*); a kiosk check-in also notifies reception (`KIOSK_CHECK_IN`).
3. Doctor or reception calls the next patient → called patient receives `TOKEN_CALLED` and the new
   first waiting patient receives `QUEUE_NEAR_TURN`. Recall adds `TOKEN_RECALLED` (message includes
   `call #N`), skip adds `TOKEN_SKIPPED` with the reason, start/complete add
   `CONSULTATION_STARTED` / `CONSULTATION_COMPLETED`.
4. Walk-in token issued by reception → patient receives `TOKEN_ISSUED` (and `QUEUE_NEAR_TURN` when
   first in the queue).
5. Day-before reminder: with an appointment booked for **tomorrow**, wait for the reminder job (or
   restart the backend with `NOTIFICATION_REMINDER_INITIAL_DELAY_MS=5000` and
   `NOTIFICATION_REMINDER_INTERVAL_MS=15000` to see it run quickly) → patient receives
   `APPOINTMENT_REMINDER` (*Appointment reminder*). Running the job again creates no duplicate.

### 4. Admin audit trail (browser)

Sign in as `admin@mediqueue.test` / `Admin@1234` → **Audit Trail** → the Action dropdown now
includes `NOTIFICATION_READ` and `NOTIFICATIONS_READ_ALL`. Reading a notification shows
`NOTIFICATION_READ` with entity `NOTIFICATION #id` and details `{"type":"…"}`; marking all read
shows `NOTIFICATIONS_READ_ALL` with entity `USER #id` and `{"updated":n}`.

### 5. API smoke test (PowerShell)

See the ready-to-paste script at the end of `docs/api-documentation/notifications.md` (unread
counts → inbox filters → mark one read → mark all read → cross-account `404` → unknown filter
`400`). A `401` is returned for every `/api/notifications/**` endpoint without a token.

Live verification performed for Phase 7 (services running locally: Redis, Spring Boot on 8080,
Vite on 5173, real PostgreSQL 16 `mediqueue_db`):

- A 116-check end-to-end API script passed 110 checks; the 6 non-passing checks were script
  expectations, not backend defects: rows written inside the same transaction are ordered
  `TOKEN_CHECKED_IN` newer than `QUEUE_NEAR_TURN` (kiosk check-in) and `TOKEN_ISSUED` newer than
  `QUEUE_NEAR_TURN` (walk-ins), and a repeated mark-read returns the PostgreSQL-stored microsecond
  `readAt` instead of the first response's nanosecond value. An 11-check recheck confirmed all of
  them (5 `QUEUE_NEAR_TURN` rows with exact messages, dedupe keys, idempotent mark-read, audit
  still 1 row) — 11/11 passed.
- An 18-check role and audit script passed 18/18: Asha `read-all` → `{updated:8, unread:0}` then
  `{updated:0, unread:0}` with an empty unread list; Ravi 2 inbox items (unread `KIOSK_CHECK_IN` +
  read `Appointment slot released`) and mark-read → unread 0; admin inbox empty; Dr. Vikram Mehta
  6 `APPOINTMENT_*` items all linking `/doctor/appointments` with no `APPOINTMENT_REMINDER`; lab
  and pharmacy staff inboxes reachable and empty; audit trail `NOTIFICATION_READ` 3 rows and
  `NOTIFICATIONS_READ_ALL` 2 rows.
- All 16 notification types were generated live: 40 rows (6 `APPOINTMENT_BOOKED`, 5
  `APPOINTMENT_RESCHEDULED`, 5 `APPOINTMENT_CANCELLED`, 1 `APPOINTMENT_COMPLETED`, 1
  `APPOINTMENT_NO_SHOW`, 1 `APPOINTMENT_REMINDER`, 3 `TOKEN_ISSUED`, 2 `TOKEN_CHECKED_IN`, 1
  `KIOSK_CHECK_IN`, 5 `QUEUE_NEAR_TURN`, 4 `TOKEN_CALLED`, 1 `TOKEN_RECALLED`, 2 `TOKEN_SKIPPED`, 1
  `CONSULTATION_STARTED`, 1 `CONSULTATION_COMPLETED`, 1 `WELCOME`). Dedupe keys stored:
  `APPOINTMENT_REMINDER:5:2026-12-16` and `NEAR_TURN:8`, `:9`, `:12`, `:13`, `:14`. The reminder
  job (restarted with `NOTIFICATION_REMINDER_INITIAL_DELAY_MS=8000`,
  `NOTIFICATION_REMINDER_INTERVAL_MS=10000`) ran repeatedly during a ~13 s observation window and
  kept exactly one reminder for the tomorrow booking. 62 new `audit_logs` rows (89 → 151), 9
  `queue_events` and 5 Redis `mediqueue:queue:latest:*` keys were produced. Four appointments
  dated today (2026-12-15) for Dr. Vikram Mehta were inserted with SQL only as preconditions
  (today's slots were already in the past) so kiosk/manual check-in, today's queue actions and
  `COMPLETED` / `NO_SHOW` transitions could be exercised.
- Browser checks (in-app browser, signed in as Asha): landing page Phase 7 note; sidebar
  **Notifications** badge 9 and topbar bell `Notifications, 9 unread`; `/notifications` page with
  **All** / **Unread (9)**, 9 items; **Mark as read** on the first item showed
  `Marked “Appointment marked no-show” as read.`, dropped both badges to 8, changed the filter to
  **Unread (8)** and left the item with a read timestamp and only **Open**; the **Unread** filter
  listed only the 8 unread items; **Open** navigated to `/patient/appointments` without a page
  reload. After the harness stopped the background services mid-session and the browser
  automation turn expired (`BROWSER_TURN_INACTIVE`), the remaining role flows (Asha mark-all-read,
  reception/doctor/admin/lab/pharmacy inbox rendering) were verified through the API and audit
  data with the 18-check script instead of in the browser.
- Live test data was removed afterwards (notifications, audit rows above id 152, queue events,
  extra check-ins/tokens/appointments, the temporary `phase7.tester@example.com` account, reset
  sequences, deleted Redis keys → `DBSIZE 0`), restoring the seed state: 10 users, 1 patient, 2
  appointments, 2 tokens, 1 check-in, 0 queue events, 89 audit rows, 0 notifications.

---

## How to verify — Phase 8

Start Redis, the backend and the frontend (Global Setup above). The demo data has one patient
(Asha Rao, `asha.rao@example.com` / `Patient@1234`), one doctor with upcoming/past appointments
(Dr. Vikram Mehta, `dr.vikram.mehta@mediqueue.test` / `Doctor@1234`, Kothrud branch), one lab staff
account (`neha.lab@mediqueue.test` / `Staff@1234`, Kothrud `LAB-1`), one pharmacy staff account
(`arjun.pharmacy@mediqueue.test` / `Staff@1234`, Kothrud `PHARM-1`) and `admin@mediqueue.test` /
`Admin@1234`.

> Orders can only be raised for a patient who has an appointment with that doctor, and counters only
> act on **today's** tokens. If you use the seeded accounts on a date other than the seed's
> appointment dates, first book an appointment for today (or use a doctor who already has one) — the
> order form lists the doctor's patients automatically.

### 1. Doctor: raise laboratory and pharmacy orders (browser)

1. Sign in as `dr.vikram.mehta@mediqueue.test` / `Doctor@1234` and open **Service Orders**
   (`/doctor/service-orders`).
2. The context card shows the doctor's branch and two counter cards — **Laboratory counter**
   (`LAB-1`) and **Pharmacy counter** (`PHARM-1`) — with the per-patient average minutes.
3. Choose patient *Asha Rao* in the form, keep **Laboratory**, pick a service such as
   *Complete Blood Count*, add optional notes and press **Create Laboratory order**.
4. Expected: a success alert `Issued token L-001 for Asha Rao — Complete Blood Count at … The patient
   has been notified.`, the order appears in *Orders raised by you* with status **Waiting**, and the
   form's service name/notes reset.
5. Switch the service type to **Pharmacy**, choose *Paracetamol 650mg* and submit → token `P-001` is
   issued in the pharmacy queue (independent sequence).
6. Validation checks: submitting with an empty service name shows the inline error; if the
   selected type has no counter at the branch, the submit button is disabled with an info alert.

### 2. Laboratory staff: run the laboratory counter (browser)

1. Sign in as `neha.lab@mediqueue.test` / `Staff@1234` → you land on **Laboratory Queue**
   (`/lab/queue`).
2. Select the Kothrud laboratory counter (`Central Laboratory - Sample Collection — Kothrud Main
   Branch`) if it is not the first option. The live board shows **Waiting next (1)** with `L-001`, the waiting list table (patient, service, notes,
   requested time) and the recently-closed list.
3. Press **Call next patient** → `L-001` moves to **Called — proceed to the counter**; the patient
   receives a `SERVICE_TOKEN_CALLED` notification; the live badge stays green (WebSocket snapshot).
4. Press **Recall called patient** → call count becomes 2 and the recall time updates.
5. Press **Start service** → the token appears under **In service at the counter**; the button
   states update (Call next is disabled while a service is in progress).
6. Press **Complete service** → token moves to **Recently closed** with outcome **Completed** and
   close reason `Service completed`; a success alert confirms the patient was notified
   (`SERVICE_TOKEN_COMPLETED`).
7. Raise a second laboratory order (Doctor page) → `L-002`. Back in the lab console call it, then
   **Skip called patient** with no reason → skipped with the default reason
   `Patient did not respond when called`; or type a custom reason (≤ 200 chars) in the skip form.
8. Raise a third order → `L-003`. Use **Cancel token** on its waiting row, optionally with a custom
   reason → `Cancelled at the counter` or your reason; the row leaves the active queue and appears
   under **Recently closed** with outcome **Cancelled**.
9. Try a past/future date in the date picker → the board loads read-only; all action buttons are
   disabled with the info alert that actions are available only for today's queue.

> Raising an order on the doctor page is not broadcast (only counter actions emit snapshots), so a new
> token appears in an already-open console within 15 seconds through a silent background refresh, or
> immediately when you press **Refresh**.

### 3. Pharmacy staff: independent pharmacy counter (browser)

1. Sign in as `arjun.pharmacy@mediqueue.test` / `Staff@1234` → **Pharmacy Queue**
   (`/pharmacy/queue`).
2. Select the Kothrud counter (`Main Pharmacy Counter — Kothrud Main Branch`). The pharmacy board is
   completely independent from the laboratory board: it shows `P-001` waiting (not `L-001`), its own
   counters and its own recently-closed list.
3. Run **Call next → Start service → Complete service**. The patient receives pharmacy notifications
   (`Pharmacy token called — P-001`, `Pharmacy service completed` with "collect your medicines").
4. Role isolation: an anonymous call to `/api/pharmacy/queue` or a lab token on any `/api/pharmacy/**`
   path returns `401` / `403` respectively (same for pharmacy staff on `/api/lab/**`).

### 4. Patient: service tokens, live position and notifications (browser)

1. Sign in as `asha.rao@example.com` / `Patient@1234` and open **Service Tokens**
   (`/patient/service-tokens`).
2. Each issued token shows its type pill (Laboratory/Pharmacy), status pill, queue (`LAB-1` /
   `PHARM-1`), branch & hospital, service name, ordering doctor, notes and timestamps.
3. Active tokens show the live position panel: **You are next in line** (when first waiting), or
   `n patient(s) ahead`, estimated wait (`patientsAhead × avg minutes`), average per patient and
   the call count / called time. While any token is active the page refreshes automatically every
   12 seconds (subtitle shows `refreshes automatically`).
4. Filter with **All / Active / Closed**; complete, skipped and cancelled tokens show outcome pills
   and the close reason (`Service completed`, `Patient did not respond when called`, custom reason).
5. Open **Notifications** (`/notifications`): the `SERVICE_TOKEN_*` items
   appear with the **Service** category pill; the unread badge in the sidebar/topbar updates. Click
   **Open** → navigates to `/patient/service-tokens`.

### 5. Public service-queue display (browser, no sign-in)

1. Open `http://localhost:5173/service-display` in a private window (no login).
2. Pick a counter in the dropdown (e.g. `Central Laboratory - Sample Collection (LAB-1) — Laboratory,
   Kothrud Main Branch` or `Main Pharmacy Counter (PHARM-1) — Pharmacy, Kothrud Main Branch`). The page shows
   **Now serving**, **Called — please proceed**, **Waiting next** and the six counts — token numbers
   only, never patient names, phones or notes.
3. With a second window on the lab console, perform call/start/complete → the display updates over
   WebSocket (Live badge green, "streaming live over WebSocket"). If the WebSocket drops it falls back
   to 10-second polling (`refreshing every 10 seconds`).

### 6. Admin audit trail (browser)

Sign in as `admin@mediqueue.test` / `Admin@1234` → **Audit Trail**. Use the quick-action dropdown to
filter `SERVICE_TOKEN_ISSUED`, `SERVICE_TOKEN_CALLED`, `SERVICE_TOKEN_RECALLED`,
`SERVICE_TOKEN_SKIPPED`, `SERVICE_STARTED`, `SERVICE_COMPLETED`, `SERVICE_TOKEN_CANCELLED` — each
row shows actor email, entity `SERVICE_TOKEN #id` and a JSON `details` string with tokenNumber,
queueId, serviceType, patientId, serviceName, status and extras (`callCount`, `reason`,
`durationSeconds`, `fromStatus`).

### 7. API smoke test (PowerShell)

See the ready-to-paste script at the end of `docs/api-documentation/service-queues.md` (doctor context
→ create lab + pharmacy orders → validation errors → lab call-next / recall / start / complete →
second order call / skip → third order cancel with default reason → pharmacy independent board →
patient service tokens → kiosk queues + snapshot → 403 cross-role checks → notifications → audit).
Every `/api/lab/**`, `/api/pharmacy/**`, `/api/doctor/service-orders/**` and
`/api/patients/me/service-tokens` endpoint returns `401` without a token; the only anonymous
Phase 8 endpoints are the two `GET /api/kiosk/service-queue/**` reads.

### Live verification result (16 Dec 2026, PostgreSQL 16 + Redis + Spring Boot + Vite)

- **Automated suite:** `./mvnw test` → **311 tests, 0 failures, 0 errors, 0 skipped** across 29 test
  classes (includes `ServiceQueueServiceTest` 13, `ServiceQueueBroadcastServiceTest` 6,
  `ServiceQueueIntegrationTest` 4, `NotificationServiceTest` 40, `StompAuthChannelInterceptorTest` 11).
- **REST live matrix:** a 189-check Node script against `http://localhost:8080/api` returned
  **186 PASS**. The 3 failures were mistakes in the script's expectations, not backend defects:
  two checks computed "today" in UTC (`2026-12-15`) while the server's Asia/Kolkata queue date was
  `2026-12-16`, and one check expected the notification type `SERVICE_COMPLETED` while the actual
  notification type is `SERVICE_TOKEN_COMPLETED` (only the audit action is named `SERVICE_COMPLETED`).
  A recheck script using the server's `tokenDate` and the real enum names passed **6/6**.
- **STOMP live snapshots:** an anonymous Node WebSocket subscriber on
  `/topic/service-queue/4/2026-12-16` received a `SERVICE_QUEUE_UPDATED` snapshot for each of
  call-next (called `L-006`, callCount 1), start-service (inService `L-006`, called `null`) and
  complete-service (inService `null`, queue empty, completed 2, total 6) with token numbers only —
  no patient names, phones, services or doctors in the payload. Subscribing to `/topic/hacked`
  returned a STOMP `ERROR` frame ("not allowed").
- **Redis:** `mediqueue:service-queue:latest:4:2026-12-16` held the latest snapshot JSON
  (`SERVICE_QUEUE_UPDATED`, `"completed":2`) with a TTL of ~893 s (policy 900 s), and
  `PUBSUB NUMSUB mediqueue:service-queue:updates` reported 1 relay subscriber.
- **Browser (in-app browser, Vite dev server, real login form):** signed in as doctor, lab staff,
  pharmacy staff and patient. The doctor's `/doctor/service-orders` showed the branch context cards
  (`LAB-1`, `PHARM-1`) and 9 orders including the new live order `L-007` (*ECG (Resting)*, notes
  "UI live check"). In the lab console (`/lab/queue`, Kothrud counter) `L-007` appeared in the
  waiting list; pressing **Call next patient** produced the notice `Called token L-007 (Asha Rao) —
  ECG (Resting).`, **Start service** produced `Service started for token L-007 (Asha Rao).`, and
  **Complete service** produced `Service completed for token L-007 (Asha Rao). The patient has been
  notified.` A second anonymous tab on `/service-display?queueId=4`, never reloaded, updated live
  over WebSocket through `CALLED — PLEASE PROCEED / L-007`, `NOW SERVING / L-007 / In service at
  the counter`, and back to idle (`Completed 3`, `Skipped 2`, `Cancelled 2`). The patient's
  `/patient/service-tokens` showed `9 tokens · 0 active · 9 closed` with `L-007` COMPLETED,
  timestamps for Called / Service started / Completed and `Service completed.`; `/notifications`
  listed the `SERVICE` items `Laboratory token issued — L-007`, `Laboratory token called — L-007`
  and `Laboratory service completed` ("Please collect your reports from the counter."). The
  pharmacy console (`/pharmacy/queue`, `Main Pharmacy Counter`) showed its own board with
  `P-001 COMPLETED` and `P-002 CANCELLED` (`Cancelled at the counter`) and no laboratory tokens.
  (Accessibility `click` did not trigger React handlers in this automation harness, so buttons were
  activated with DOM `element.click()` through script evaluation.)
- **Counts after all live checks:** 26 `SERVICE` notifications — issued 9, called 7, recalled 1,
  skipped 2, completed 4 (3 laboratory + 1 pharmacy), cancelled 3; 25 unread after one item was
  marked read. Audit rows: `SERVICE_TOKEN_ISSUED` 9, `SERVICE_TOKEN_CALLED` 7,
  `SERVICE_TOKEN_RECALLED` 1, `SERVICE_TOKEN_SKIPPED` 2, `SERVICE_STARTED` 4, `SERVICE_COMPLETED` 4
  (latest `L-007` with numeric `durationSeconds`), `SERVICE_TOKEN_CANCELLED` 3.
- **Frontend production build:** `npm run build` → 163 modules, `dist/index.html` 0.83 kB, CSS
  36.56 kB, JS 620.04 kB (only the >500 kB chunk-size warning).
- **Cleanup:** test service tokens, notifications, audit rows `> 152` and the temporary patient
  `phase8.tester@example.com` were removed, sequences reset and Redis keys deleted — database back
  to the seed baseline (10 users, 1 patient, 2 appointments, 2 doctor-queue tokens, 1 check-in,
  0 notifications, 89 audit rows, 6 service queues, 0 service tokens) and Redis `DBSIZE 0`.

---

## How to verify — Phase 9

Start Redis, the backend and the frontend (Global Setup above). Demo accounts are unchanged:
`admin@mediqueue.test` / `Admin@1234`, `asha.rao@example.com` / `Patient@1234`,
`dr.vikram.mehta@mediqueue.test` / `Doctor@1234`, `ravi.reception@mediqueue.test` /
`Staff@1234`, `neha.lab@mediqueue.test` / `Staff@1234`, `arjun.pharmacy@mediqueue.test` /
`Staff@1234`.

### 1. Language, large text and accessibility toolbar (browser)

1. Open `http://localhost:5173` (landing page). The topbar shows a language dropdown
   (`English`), an `A+` large-text toggle and a voice toggle.
2. Change the language to `हिंदी` and then `मराठी` → all landing-page text (hero, buttons, Phase 9
   note, footer) switches immediately and `<html lang>` becomes `hi` / `mr` (check in DevTools).
3. Open `/login` and `/register` → the toolbar is above the form and the form labels, buttons and
   validation messages are translated. Switch to `English` → text returns to English.
4. Press `A+` → `html.large-text` is applied and the whole page text visibly scales up (~19%);
   press again to return.
5. Reload the page → language and large-text choice persist (`localStorage` key
   `mediqueue.preferences`).
6. Press `Tab` from the top of the page → the first focusable element is the *Skip to main
   content* link; `Enter` moves focus to `<main id="main-content">`.

### 2. Kiosk, public displays and voice announcements (browser)

1. Open `/kiosk` (no sign-in) → the toolbar and kiosk labels are translated; the kiosk works as
   before (enter appointment reference / phone → check-in steps).
2. Open `/queue-display` in a private window → choose a doctor and date, enable the voice toggle
   (speaker icon, `aria-pressed="true"`). When the toggle is turned on, a short test phrase is
   spoken in the selected language. With a doctor console action (call / recall) on another
   window, the display updates live and speaks `Token T 002. Please proceed to Dr. Vikram Mehta.`
   (or the Hindi/Marathi translation); the same call is not repeated on subsequent polls.
3. Open `/service-display` → same behaviour for lab/pharmacy tokens (`Token L 002. Please proceed
   to the Laboratory counter.`).
4. In a browser without Web Speech API support the voice toggle is disabled with a visible hint
   instead of failing silently (e.g. in the in-app browser harness check the `title`/hint text).

### 3. Caregiver-assisted booking (browser)

1. Sign in as `asha.rao@example.com` / `Patient@1234` → open **Find Care** (`/patient/find-care`),
   pick a doctor and an available slot.
2. Tick **Book with caregiver assistance** → the caregiver fields appear. Submit with an empty
   name → inline error `Caregiver name is required for caregiver-assisted booking.` appears; enter
   an invalid phone (e.g. `abc`) → `Caregiver phone must be 7-20 characters using digits, spaces,
   +, -, or parentheses.`
3. Fill name *Priya Rao*, relationship *Parent* (the dropdown offers Spouse, Parent, Child,
   Sibling, Relative, Friend, Attendant, Other), phone *9876543210*, choose a reason and book →
   the success message mentions *Caregiver assistance recorded for Priya Rao (Parent).*
4. Open **My Appointments** (`/patient/appointments`) → the new card shows a
   `Caregiver-assisted booking` tag with the caregiver name, relationship and phone.
5. Book a second appointment without ticking the box → no caregiver tag is shown.
6. Open **Audit Trail** as admin later → `APPOINTMENT_BOOKED` rows show `assistedBooking`,
   `bookedBy`, `caregiverName` and `caregiverRelationship` in details, and never the caregiver
   phone.

### 4. Admin analytics dashboard (browser)

1. Sign in as `admin@mediqueue.test` / `Admin@1234` → the sidebar now lists **Analytics**
   (`/admin/analytics`) before Audit Trail.
2. The page loads with the default range (last 7 days ending today) and shows 9 KPI cards: Total
   registered patients, Daily appointments, Completed consultations, Pending appointments,
   Current queue size, Average waiting time, Average consultation time, No-show rate, Peak
   hospital hour.
3. Below: **Daily appointments** stacked bars (Completed / Booked / Cancelled / No-show legend),
   **Peak hospital hours** grouped bars (Appointments starting vs Check-ins), **Department-wise
   patient counts** horizontal bars, **Doctor workloads** table, **Branch-wise operational
   reports** cards and **Service queue volumes** table.
4. Change `from` / `to` and press **Apply range** → all sections update; use the presets **Today**,
   **Last 7 days**, **Last 30 days** → the active preset is highlighted.
5. Validation: set `from` after `to` → inline error `The start date must be on or before the end
   date.`; set a span > 366 days → `The report range can span at most 366 days.`; the request is
   not sent.
6. Open **Audit Trail** → filter quick action `ANALYTICS_VIEWED` → rows show entity
   `ANALYTICS 2026-12-10..2026-12-16` and details `{from, to, dailyAppointments,
   completedConsultations, pendingAppointments, currentQueueSize}`.
7. Non-admin roles cannot open `/admin/analytics` (redirected / forbidden), and
   `GET /api/admin/analytics/overview` returns `403` for them, `401` anonymously.

### 5. API smoke test (PowerShell)

```powershell
$base = "http://localhost:8080/api"

# Admin login
$admin = (Invoke-RestMethod -Method Post -Uri "$base/auth/login" -ContentType "application/json" -Body (@{ email = "admin@mediqueue.test"; password = "Admin@1234" } | ConvertTo-Json)).accessToken
$h = @{ Authorization = "Bearer $admin" }

# Default range (last 7 days)
Invoke-RestMethod -Uri "$base/admin/analytics/overview" -Headers $h | ConvertTo-Json -Depth 6

# Explicit range
Invoke-RestMethod -Uri "$base/admin/analytics/overview?from=2026-12-10&to=2026-12-16" -Headers $h | Select-Object from, to, totalRegisteredPatients, dailyAppointments, completedConsultations, pendingAppointments, currentQueueSize, averageWaitingTimeMinutes, noShowRate, peakHour

# Validation errors (expect 400 with the documented messages)
Invoke-RestMethod -Uri "$base/admin/analytics/overview?from=2026-12-16&to=2026-12-10" -Headers $h

# Unauthenticated (expect 401)
Invoke-RestMethod -Uri "$base/admin/analytics/overview"
```

Caregiver-assisted booking API check (patient token):

```powershell
$patient = (Invoke-RestMethod -Method Post -Uri "$base/auth/login" -ContentType "application/json" -Body (@{ email = "asha.rao@example.com"; password = "Patient@1234" } | ConvertTo-Json)).accessToken
$ph = @{ Authorization = "Bearer $patient" }

# Find an available slot first, e.g. GET "$base/catalog/doctors/{id}/slots?date=..."
# then POST "$base/patients/me/appointments" with:
# { doctorId, scheduleId, appointmentDate, startTime, bookedForSomeoneElse = $true,
#   caregiverName = "Priya Rao", caregiverRelationship = "Daughter", caregiverPhone = "9876543210" }
# Expect 201 with assistedBooking = true and the caregiver fields echoed back.
# Removing caregiverName while bookedForSomeoneElse = $true → 400
# "Caregiver name is required for caregiver-assisted booking."
```

### Live verification result (16 Dec 2026, PostgreSQL 16 + Redis + Spring Boot + Vite)

- **Automated suite:** `./mvnw test` → **328 tests, 0 failures, 0 errors, 0 skipped** across 32
  test classes (includes `AnalyticsServiceTest` 7, `AnalyticsIntegrationTest` 4,
  `CaregiverBookingIntegrationTest` 6).
- **REST live checks:** an 86-check Node script against `http://localhost:8080/api` returned
  **86 passed, 0 failed**. `/api/admin/analytics/overview` returned real aggregates for the default
  and explicit ranges, `400` for inverted / over-366-day ranges, `401` anonymously and `403` for
  non-admin roles; caregiver-assisted booking returned `201` with persisted caregiver fields and
  an audit row without the caregiver phone; plain bookings stayed `assistedBooking = false`;
  `ANALYTICS_VIEWED` rows appeared in the audit trail.
- **Browser (in-app browser, Vite dev server):** language switch persisted across landing, login,
  register and kiosk (`<html lang>` en/hi/mr, translations for headings, labels and buttons,
  `mediqueue.preferences` in `localStorage`); large-text mode toggled `html.large-text`
  (root font-size 16px → 19px, `aria-pressed` true/false); the skip link and `<main id="main-content">`
  were present on every checked public page; on `/queue-display` the voice toggle spoke the test
  phrase `Voice announcements are on.` (`lang: en-IN`, `rate: 0.92`) through `speechSynthesis` and
  `aria-pressed`/the preference followed the toggle (no doctor call was triggered during this
  browser pass; the live token announcements rely on the same code path); caregiver-assisted
  booking worked from Find Care (empty name and bad phone inline errors, then success message
  `Caregiver assistance recorded for Meera Rao (Parent).`) and the card on My Appointments showed
  the `Caregiver-assisted booking` tag with `Meera Rao (Parent) helped with this booking ·
  9876543210.`; the admin dashboard showed 9 KPI cards, daily stacked bars, peak-hour grouped
  bars, department horizontal bars, doctor workload table, 3 branch report cards, empty states,
  working presets (Today / Last 7 days / Last 30 days), both range validation errors with the
  range unchanged; the Audit Trail filter `ANALYTICS_VIEWED` listed `ANALYTICS #from..to` rows
  and `APPOINTMENT_BOOKED` rows showed `assistedBooking`, `bookedBy`, `caregiverName` and
  `caregiverRelationship` with no phone.
- **Frontend production build:** `npm run build` → built successfully (169 modules; only the
  standard >500 kB chunk-size warning).
- **Cleanup:** verification rows were removed and sequences reset — database back to the seed
  baseline (users 10, patients 1, appointments 2 with `assisted_booking = false`, 2 doctor tokens,
  1 check-in, 0 notifications, 89 audit rows, 6 service queues, 0 service tokens; the 4 Phase 9
  columns and 2 constraints remain) and Redis `DBSIZE 0`; services stopped.

---

## Testing

```powershell
cd .\backend
.\mvnw.cmd test
```

Expected results after Phase 9: **328 tests, 0 failures, 0 errors** (32 test classes).

| Test class | Tests | What is verified |
|------------|-------|------------------|
| `HealthServiceTest` | 3 | UP when DB + Redis reachable; DEGRADED when Redis down; DOWN when DB unreachable |
| `HealthControllerTest` | 2 | `GET /api/health` → 200 + JSON when UP; 503 when DOWN |
| `JwtServiceTest` | 8 | Claims (sub, uid, role, jti), unique `jti`, expiry, tampered/foreign-key token, issuer check, weak-secret rejection |
| `AuthServiceTest` | 7 | Registration + audit, duplicate email, login success/lastLogin, wrong password, unknown email, disabled account, logout denylist |
| `PatientServiceTest` | 5 | Profile read, trimmed update + audit, wrong current password, password reuse rejection, password change + audit |
| `AdminUserServiceTest` | 6 | Staff creation rejects PATIENT role, duplicate email, success + audit, self-disable blocked, last-admin protection, status change |
| `HospitalServiceTest` | 6 | Hospital/branch creation, duplicate codes, code normalization, enable/disable, 404s, audit records |
| `DepartmentServiceTest` | 3 | Department creation under branch, duplicate code, update/disable |
| `DoctorServiceTest` | 15 | Atomic doctor creation, duplicate email, update, enable/disable, delete cascade + audit detach, schedule window/overlap validation, schedule CRUD |
| `AppointmentServiceTest` | 42 | Slot generation (grid, capacity = min(slotsPerDay, maxTokens), BOOKED/PAST/AVAILABLE, horizon, disabled chain), patient/reception booking, conflicts, reschedule, cancel, doctor/reception status transitions, lists, lookup, token sync, audit actions |
| `QrCodeServiceTest` | 8 | Payload format, key derivation/fallback, constant-time verification of valid/tampered/foreign-key/malformed payloads, PNG data URL generation |
| `TokenServiceTest` | 23 | Automatic issuance on booking, daily per-doctor `T-%03d` numbering, reschedule/cancel/status sync, patient scopes + ownership, reception filters, QR visibility rules, walk-in rules (no hours today, daily limit, disabled patient, unknown doctor), audit actions |
| `CheckInServiceTest` | 14 | QR verification + check-in, reuse 409 (incl. unique-constraint race), cancelled/closed/expired/future window errors, disabled facility, manual check-in, kiosk anonymous check-in and response anonymity, walk-in token creation, audit rows |
| `UserRepositoryTest` | 3 | Case-insensitive email lookup, unique-email constraint, role/query specification filters |
| `DoctorRepositoryTest` | 4 | Doctor specification filters (department, query), unique schedule slot constraint, doctor count per department |
| `AuthAndUserIntegrationTest` | 14 | Full MockMvc flows on H2: register/login/me, 409 duplicate, 400 validation, 401/403 RBAC, staff lifecycle, filters, profile + password change, logout revocation, audit trail |
| `CareNetworkIntegrationTest` | 6 | MockMvc care-network flows: admin CRUD + RBAC, duplicate codes, doctor create/login/disable, schedule conflicts, catalog visibility chain, doctor delete + audit trail |
| `AppointmentIntegrationTest` | 5 | MockMvc appointment flows on H2: slots + booking + duplicate 409, patient reschedule/cancel + slot release, doctor status workflow and ownership, reception booking/cancel/reschedule/status/lookup, RBAC and audit trail |
| `TokenAndCheckInIntegrationTest` | 6 | MockMvc token flows on H2: booking auto-issues tokens visible to patient/reception + QR detail, reschedule/cancel token sync and cancelled QR refusal, reception QR check-in + reuse 409, public kiosk anonymity + tampered payload 400, manual check-in + walk-in (no hours today, daily limit, validation), appointment status → token sync + check-in window + RBAC + audit rows |
| `QueueServiceTest` | 35 | Queue state machine: call next / recall / skip (default reason, trimmed + truncated custom reason) / start / complete, conflict + empty-queue errors, unavailable doctor, read-only non-today dates, linked `BOOKED` appointment completed, reception board + actions, patient position rules (in consultation / called / waiting / not checked in / past / future / closed / foreign token), privacy-safe snapshot, kiosk doctors + hidden doctors, events and audit rows |
| `QueueBroadcastServiceTest` | 6 | Topic/key naming, after-commit publishing (deferred until commit, immediate without transaction), Redis latest-snapshot cache with TTL + channel publish, local fallback when Redis fails, `redis-broadcast-enabled=false` delivers locally only |
| `StompAuthChannelInterceptorTest` | 11 | STOMP `CONNECT` with valid JWT authenticates the user, anonymous `CONNECT` allowed, invalid/expired/revoked/disabled/non-Bearer headers rejected, `SUBSCRIBE` allow-list accepts `/topic/queue/{doctorId}/{date}` and `/topic/service-queue/{queueId}/{date}` topics and rejects other destinations, other frames pass through |
| `QueueIntegrationTest` | 6 | MockMvc integration flows on H2: doctor call → recall → start → complete with `queue_events` + audit rows and linked appointment sync, skip flow with default/custom reason, error paths + status codes + validation `fieldErrors.reason`, reception board + actions + RBAC, patient position/estimate/ownership, anonymous kiosk endpoints with privacy-safe snapshot |
| `NotificationServiceTest` | 40 | Inbox list all/unread filters, paging clamps, sort, unknown filter 400; unread count; mark read (audit once, idempotent, foreign 404); mark all read (audit + empty skip); every fan-out rule (welcome, booked, rescheduled same/different doctor, cancellation by patient/doctor/reception, status complete/no-show, walk-in, check-in methods, kiosk alert, call/recall/skip, consultation start/complete, near-turn dedupe); service-token notifications (issued, called, recalled, skipped with reason, completed with collect-reports/medicines next step, cancelled with reason — category `SERVICE`, link `/patient/service-tokens`, null-recipient skip); reminder job generation + idempotence; truncation, null recipient skip, unique-race handling; 22 types / 6 categories |
| `NotificationReminderJobTest` | 3 | Disabled job does nothing; enabled job delegates to `sendAppointmentReminders()`; an exception is caught and never propagates |
| `NotificationIntegrationTest` | 7 | MockMvc flows on H2: persisted inbox scoped per user (welcome, filters, cross-account 404, mark read idempotent + audit, read-all audit); booking → reschedule → patient cancel fan-out to patient/doctor/reception; reception status updates + cancel; kiosk check-in + full queue lifecycle notifications (near-turn, call, recall, skip, consultation) with reception kiosk alert; walk-in token notifications; reminder job for tomorrow's booked visits (once, deduped); 401 anonymous + every role's inbox + cross-account 404 |
| `ServiceQueueServiceTest` | 13 | Doctor order creation (lab/pharmacy prefixes, daily sequence, validation errors, patient without appointment, disabled patient, missing branch queue, token-number race → 409); staff board + counter view and capability flags; call next / recall / skip (default + custom truncated reason) / start / complete lifecycle with notifications + audit details; cancel from `WAITING`/`CALLED` and rejection for closed tokens; empty-queue, in-service, already-called and out-of-order conflicts; non-today read-only views; queue hidden when branch/hospital/queue disabled; patient token list position/estimate/ordering rules; privacy-safe kiosk snapshot + hidden queues |
| `ServiceQueueBroadcastServiceTest` | 6 | Service-queue topic `/topic/service-queue/{queueId}/{date}` and Redis key naming, after-commit publishing (deferred until commit, immediate without transaction), Redis latest-snapshot cache with TTL + channel publish, local fallback when Redis fails, `redis-broadcast-enabled=false` delivers locally only |
| `ServiceQueueIntegrationTest` | 4 | MockMvc flows on H2: doctor service-order context/list/create + RBAC + validation; lab console full lifecycle (call → recall → skip, second order call → start → complete, third order cancel) with notifications and audit rows; pharmacy scope isolation (lab credentials on `/api/pharmacy/**` → 403) and independent boards; patient service tokens, anonymous kiosk service-queue endpoints (privacy-safe snapshot) and 401/403 matrix |
| `AnalyticsServiceTest` | 7 | Mockito unit tests of `AnalyticsService`: default range (last 7 days), explicit range + audit details (`ANALYTICS_VIEWED`), inverted range / > 366-day range / malformed date validation, no-show rate edge cases (zero denominator → 0.0, rounding), metric aggregation math (waiting/consultation/service durations, peak hour ties, current queue size, branch + service queue volumes), null peak hour when no appointments |
| `AnalyticsIntegrationTest` | 4 | MockMvc flows on H2 with a seeded fixture: admin overview returns computed KPIs, daily series, department counts, doctor workloads, peak hours, branch reports and service queue volumes from real rows; explicit range honoured; validation errors 400 without audit rows; RBAC 401 anonymous / 403 patient+doctor+reception+staff; `ANALYTICS_VIEWED` audit row written with entity `ANALYTICS` and range id |
| `CaregiverBookingIntegrationTest` | 6 | MockMvc flows on H2: assisted booking persists `assistedBooking`, name, relationship, phone and returns them; booking with only a name works; missing name / invalid phone / over-long fields → 400 with the documented messages and no side effects; plain booking keeps `assistedBooking = false`; reception booking is never assisted; audit details contain caregiver name/relationship but never the phone; reschedule/cancel preserve caregiver details |

Frontend production build check:

```powershell
cd .\frontend
npm run build
```

Expected: `dist/index.html`, `dist/assets/index-*.css`, `dist/assets/index-*.js` — built successfully.

Live verification performed for Phase 3 (services running locally): 58 API assertions across auth,
catalog, RBAC, CRUD, schedule validation, visibility cascade and audit trail all passed; the UI was
checked in a browser for the admin hospitals/departments/doctors pages (including the schedules
panel and form validation) and the patient Find Care cascade and doctor detail, with zero console
errors.

Live verification performed for Phase 4 (services running locally): a 77-check API script (75
passed; the 2 non-passing checks were script expectations, not backend defects — the
foreign-doctor ownership check returned 404 as designed once retried with the correct doctor's
token, and the audit `details` field was confirmed to be a JSON string containing the booked
appointment data) and browser verification of all patient, doctor and reception appointment flows
(see **How to verify — Phase 4**). Test data created during verification was removed afterwards,
restoring the seed state (2 appointments).

---

## Common errors and solutions

| Error | Cause | Solution |
|-------|-------|----------|
| `.\mvnw.cmd` not recognised | Wrong folder | `cd .\backend` first; use `.\mvnw.cmd`, not `mvn` |
| `Psql was not found` / `psql` not recognised | PostgreSQL `bin` not on PATH | Use `setup-database.ps1` (auto-detects) or call the full path `C:\Program Files\PostgreSQL\16\bin\psql.exe` |
| `password authentication failed for user "postgres"` | Wrong superuser password | Re-run `setup-database.ps1` and type the password set during PostgreSQL installation |
| `FATAL: database "mediqueue_db" does not exist` | DB not created | Run `.\database\setup-database.ps1` |
| Backend log: `password authentication failed` for `mediqueue` | `DB_PASSWORD` not set / wrong | In the same PowerShell window: `$env:DB_PASSWORD = "MediQueue@2026"` before `.\mvnw.cmd spring-boot:run` |
| Backend fails to start: `JWT_SECRET is not set` / `must be at least 32 characters` | Missing or short signing key | Set `$env:JWT_SECRET` to a random string of ≥ 32 characters (see Terminal 3 command) |
| Health shows Redis `DOWN` (`Unable to connect to localhost:6379`) | Redis not running | Start Terminal 1 (`.\redis-server.exe redis.mediqueue.conf` inside `tools\redis`) |
| Logout succeeds but token still works after Redis is stopped | Denylist fails open when Redis is unavailable (by design) | Keep Redis running; restart the backend once Redis is back to restore revocation |
| `Schema-validation: missing table [users]` on startup | `schema.sql` not applied | Apply `database\schema.sql` (see Phase 2 database changes) |
| `Schema-validation: missing table [hospitals]` / `[doctor_schedules]` | Earlier `schema.sql` applied before Phase 3 | Re-apply the latest `database\schema.sql`, then `sample-data.sql` |
| `Schema-validation: missing table [appointments]` | Earlier `schema.sql` applied before Phase 4 | Re-apply the latest `database\schema.sql`, then `sample-data.sql` |
| UI action returns **403** while the same call works from curl/Postman | Browser opened at `http://127.0.0.1:5173` — not in `CORS_ALLOWED_ORIGINS` (default `http://localhost:5173`) | Open `http://localhost:5173`, or set `CORS_ALLOWED_ORIGINS` (comma-separated) to include the origin you use |
| Booking returns `409 This slot is no longer available. Please choose another slot.` | Someone else booked the slot after the grid was loaded | Refresh the slot grid and pick another available slot |
| `409 The patient already has another appointment during this time.` | The patient already has a booked visit overlapping that time | Choose a different slot or cancel the other appointment first |
| `400 Appointments can be booked at most 60 days in advance.` | Date beyond the 60-day booking horizon | Pick a date within the next 60 days |
| `400 The selected date is a <Day>, but this schedule runs on <Day>.` | Date does not fall on the schedule's weekday | Pick a date that matches the schedule day |
| `400 Future appointments cannot be marked as completed or no-show.` | Doctor/reception tried to close a visit before its date | Mark completed/no-show on the appointment day or later |
| `400 Past appointments cannot be cancelled online. Please contact the hospital reception.` | Patient tried to cancel a past booked visit | Reception can cancel past booked visits from the Appointments page |
| `400 Past appointments cannot be rescheduled.` | Rescheduling an appointment dated before today | Only today-or-future booked visits can be moved |
| `Schema-validation: missing table [queue_tokens]` / `[check_ins]` | Earlier `schema.sql` applied before Phase 5 | Re-apply the latest `database\schema.sql`, then `sample-data.sql` |
| `Schema-validation: missing table [queue_events]` / `missing column [called_at] in table [queue_tokens]` | Earlier `schema.sql` applied before Phase 6 | Re-apply the latest `database\schema.sql` (see Phase 6 database changes); re-run `sample-data.sql` only if you are recreating the database |
| `Schema-validation: missing table [notifications]` | Earlier `schema.sql` applied before Phase 7 | Re-apply the latest `database\schema.sql` (see Phase 7 database changes); no seed rows are needed |
| `Schema-validation: missing table [service_queues]` / `[service_tokens]` | Earlier `schema.sql` applied before Phase 8 | Re-apply the latest `database\schema.sql`, then `database\sample-data.sql` (adds the 6 sample lab/pharmacy counters) |
| `400 You can only create service orders for patients who have an appointment with you.` | Doctor tried to raise a lab/pharmacy order for a patient who never had an appointment with them | Pick a patient from the doctor's own context list, or book an appointment for that patient with this doctor first |
| `400 This patient account is disabled and cannot receive service tokens.` | Patient's login account is disabled | Re-enable the patient account (admin) before raising service orders |
| `400 No laboratory service queue is available at <Branch>.` / `No pharmacy service queue is available at <Branch>.` | The doctor's branch has no enabled/visible counter of that type | Ask the administrator to enable the branch counter (or use the other service type) |
| `400 This service queue is not available for live queue actions.` | Counter's queue, branch, hospital or department is disabled/hidden | Re-enable the care-network entity and the `service_queues` row |
| `409 Complete the current service for token L-00x before calling the next patient.` | `call-next` while a service is in progress | Complete the current service first |
| `409 Token L-00x is already called. Start the service, recall or skip it first.` | A token is already in the `CALLED` state (or a simultaneous call-next lost the race) | Start the service, recall, skip or cancel the called token first |
| `409 A service is already in progress for token L-00x.` | `start-service` while another service is in progress | Complete the active service first |
| `409 Only waiting or called tokens can be cancelled.` | Cancel requested for a completed/skipped/cancelled/already-closed token | Only `WAITING` or `CALLED` tokens can be cancelled |
| `409 A service token number conflict occurred. Please try again.` | Two orders for the same queue/day collided on token number | Submit the order again — the sequence is re-read under the queue row lock |
| `400 There are no patients waiting in this queue.` | `call-next` on an empty service queue | Raise a service order from the doctor console first |
| `400 No patient is currently called. Call the next patient first.` | Recall/skip requested when nobody is called | Call the next patient first |
| `400 Call a patient before starting the service.` / `400 No service is currently in progress.` | Start/complete service out of order | Follow the state machine: call → start → complete |
| `400 Reason must be at most 200 characters.` (with `fieldErrors.reason` on service skip/cancel) | Skip/cancel reason longer than 200 characters | Shorten the reason or leave it blank to use the default (`Patient did not respond when called` / `Cancelled at the counter`) |
| `403` for lab staff calling `/api/pharmacy/**` (or pharmacy staff calling `/api/lab/**`), or `404 Service queue not found.` when a queue of the other type is requested | URL scope and queue type must match the staff role | Lab staff use `/lab/queue`, pharmacy staff use `/pharmacy/queue` |
| All service-queue action buttons are disabled with the info alert that actions are available only for today's queue | Viewing a past/future date in the lab or pharmacy console | Switch the date back to today; service actions are deliberately today-only (server clock) |
| Lab/pharmacy console shows "No laboratory/pharmacy service queues are available right now…" | No enabled visible counter exists for that type | Enable the branch's `service_queues` row and verify its hospital → branch → department chain is active; re-run `sample-data.sql` to restore the 6 sample counters |
| `Schema-validation: missing column [assisted_booking] in table [appointments]` | The latest `database\schema.sql` (Phase 9 section) has not been applied to `mediqueue_db` | Re-apply `database\schema.sql` from PowerShell (`psql -U mediqueue -h localhost -d mediqueue_db -v ON_ERROR_STOP=1 -f .\database\schema.sql`); it is idempotent and adds the 4 `caregiver*`/`assisted_booking` columns + 2 CHECK constraints |
| `400 Caregiver name is required for caregiver-assisted booking.` | `bookedForSomeoneElse=true` (or a relationship/phone was supplied) without a caregiver name | Enter the caregiver's name or untick *Book with caregiver assistance* |
| `400 Caregiver phone must be 7-20 characters using digits, spaces, +, -, or parentheses.` | Caregiver phone contains letters or is too short/long | Use only digits, spaces, `+`, `-`, `(`, `)` — 7 to 20 characters — or leave the phone blank |
| `400 The start date must be on or before the end date.` (analytics) | `from` query parameter is later than `to` | Swap the dates or pick the range again with the date pickers |
| `400 The report range can span at most 366 days.` (analytics) | `from`/`to` range longer than a year | Shorten the range (e.g. use the Last 7 days / Last 30 days presets) |
| `400` on `GET /api/admin/analytics/overview?from=not-a-date` | Malformed date parameter (must be `YYYY-MM-DD`) | Use the date inputs on `/admin/analytics` or pass `from=2026-12-10&to=2026-12-16` style values |
| `403` when opening `/admin/analytics` or calling `/api/admin/analytics/overview` as a non-admin | Analytics is restricted to `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")` + `/api/admin/**` rule) | Sign in with an administrator account; other roles are redirected/denied by design |
| Voice announcements toggle is disabled with a hint | The browser does not expose the Web Speech API (`window.speechSynthesis` / `SpeechSynthesisUtterance`) | Use a browser with speech synthesis support; everything else on the display works without voice |
| Language or large-text choice resets after clearing site data | Preferences are stored only in `localStorage` (`mediqueue.preferences`) | Expected — choose the language / `A+` again; no server-side preference is stored |
| Portal page body (e.g. Find Care, My Appointments, admin tables) stays in English after switching language | Phase 9 translates public surfaces and the portal shell (nav, notifications, log out, footer); workspace page bodies remain English | By design — the language selector applies to the translated surfaces listed in the Phase 9 accessibility guide |
| Service queue board looks stale after editing the database by hand | Redis snapshot cache (`mediqueue:service-queue:latest:{queueId}:{date}`, 15-min TTL) holds an older copy | The next committed action or REST read refreshes it; delete the key if needed. PostgreSQL remains authoritative |
| `404 Notification not found.` on **Mark as read** / `PATCH /api/notifications/{id}/read` | The notification id does not exist or belongs to another account | Reload `/notifications`; each account can only read or mark its own rows (the UI only lists your own inbox) |
| `400 Unknown filter. Use all or unread.` | `filter` query value is anything other than `all` / `unread` | Use `?filter=all`, `?filter=unread`, or omit it |
| No `APPOINTMENT_REMINDER` appears | Reminders are created only for `BOOKED` appointments dated **tomorrow** in the server clock, and the job first runs 60 s after startup then every 30 min | Book a `BOOKED` appointment for tomorrow, or restart the backend with `NOTIFICATION_REMINDER_INITIAL_DELAY_MS=5000` and `NOTIFICATION_REMINDER_INTERVAL_MS=15000`; make sure `NOTIFICATION_REMINDER_ENABLED` is not `false` |
| A patient sees *"You are next in line"* only once for a token | `QUEUE_NEAR_TURN` is deduped with `NEAR_TURN:{tokenId}` | By design — one near-turn notification per token; later queue changes do not repeat it |
| Marking an already-read notification returns `200` with no new audit row | `markRead` is idempotent | Expected — `NOTIFICATION_READ` is written only on the first transition to read |
| Backend fails to start: QR key must be at least 32 characters | `QR_SIGNING_KEY` is set but too short, or `JWT_SECRET` (the fallback) is too short | Use a random key of ≥ 32 characters for `QR_SIGNING_KEY` / `JWT_SECRET` |
| `400 Check-in opens on 22 Dec 2026.` | Token date is in the future (e.g. the seeded waiting token) | Check in only on the token's `tokenDate` |
| `400 This QR code is not valid for MediQueue.` | Payload is malformed/tampered or was generated with a different signing key (e.g. backend restarted with a new random `JWT_SECRET` and `QR_SIGNING_KEY` was blank) | Copy the payload fresh from **My Tokens**; set a stable `QR_SIGNING_KEY` or `JWT_SECRET` across restarts if QR passes must survive restarts |
| `409 This token has already been checked in.` | QR scanned twice (kiosk or reception) or token already `CHECKED_IN`/`IN_CONSULTATION`/`COMPLETED` | Use the patient's token detail to confirm the check-in; no further action |
| `400 This token has been cancelled and can no longer be checked in.` | Appointment was rescheduled or cancelled, voiding the token | Use the replacement token issued for the new slot |
| `400 <Doctor Name> has no consultation hours today. Walk-in tokens cannot be issued.` | Walk-in issued for a doctor whose weekly schedule has no enabled window today | Choose a doctor on duty today or book a normal appointment for another date |
| `409 Today's token limit for <Doctor Name> has been reached (<n> tokens).` | Walk-in requested after the doctor's daily capacity (`Σ min(slotsPerDay, maxTokens)`) is exhausted | Choose another doctor or book for another day |
| `400 This doctor is not available for check-in today.` | Doctor, department, branch or hospital is disabled | Re-enable the care-network entity or contact the administrator |
| Live badge shows `Reconnecting…` (or `Live updates offline`) and patient/display pages seem frozen | WebSocket not reaching the backend — backend not running, page opened without the Vite `/ws` proxy, or a proxy/firewall blocks upgrades | Keep the backend on 8080 and open the app through Vite (`http://localhost:5173`); `frontend\vite.config.js` must keep the `/ws` proxy entry; `/queue-display` and `/service-display` fall back to 10-second REST polling while disconnected |
| Display page shows `refreshing every 10 seconds` instead of `streaming live over WebSocket` | The WebSocket is disconnected, so the display is on its polling fallback | Check the Live badge and the `/ws` connection (previous row); the board still updates every 10 s |
| Browser console / STOMP error `Invalid or expired token for WebSocket connection.` or `Token has been revoked. Please sign in again.` | JWT expired (15 min), user logged out, or the backend was restarted with a new random `JWT_SECRET` | Sign in again — the queue client retries every 3 s and reconnects automatically once the token is valid |
| STOMP error `Subscription to destination '...' is not allowed.` | Client tried to subscribe outside the allow-listed queue topics | Subscribe only to `/topic/queue/{doctorId}/{yyyy-MM-dd}` or `/topic/service-queue/{queueId}/{yyyy-MM-dd}` (the only allow-listed destinations) |
| All queue buttons are disabled with the info alert *"Queue actions … are available only for today's queue"* | Viewing a past or future date in the doctor console or reception board | Switch the date back to today; actions are deliberately today-only (server clock) |
| `409 Complete the current consultation for token T-00x before calling the next patient.` | Tried to call the next patient while a consultation is in progress | Complete the current consultation first |
| `409 Token T-00x is already called. Start the consultation, recall or skip it first.` | A token is already in the called state (also the loser of two simultaneous call-next clicks) | Start the consultation, recall or skip the called token, then call the next patient |
| `409 A consultation is already in progress for token T-00x.` | Start-consultation requested while another consultation is active | Complete the active consultation first |
| `400 There are no checked-in patients waiting in the queue.` | Call-next on an empty queue | Check in a waiting token or issue a walk-in token for that doctor today |
| `400 No patient is currently called. Call the next patient first.` | Recall or skip requested when nobody is called | Call the next patient first |
| `400 Call a patient before starting the consultation.` / `400 No consultation is currently in progress.` | Start/complete consultation out of order | Follow the state machine: call → start → complete |
| `400 This doctor is not available for live queue actions.` | Doctor, department, branch or hospital is disabled | Re-enable the care-network entity or pick another doctor |
| `400 Reason must be at most 200 characters.` (with `fieldErrors.reason`) | Skip reason longer than 200 characters | Shorten the reason or leave it blank to use the default `Patient did not respond when called` |
| Queue state looks different after editing the database by hand | Redis snapshot cache (`mediqueue:queue:latest:{doctorId}:{date}`, 15-min TTL) still holds an older copy | The next committed queue action or REST read refreshes it; delete the key if needed. PostgreSQL remains authoritative |
| `POST /api/admin/users` returns 400 `Doctor accounts must be created from the Doctors management endpoint...` | Trying to create a DOCTOR from Users & Access | Use **Doctors & Schedules** (or `POST /api/admin/doctors`) |
| Schedule rejected with `...overlaps an existing schedule...` or `window must be an exact multiple of the slot duration` | Schedule rule violated | Pick a non-overlapping window whose length is a multiple of the slot duration |
| Schedule times look shifted (e.g. 09:00 shown as 14:30) | `hibernate.jdbc.time_zone` set on a non-UTC JVM | Keep it unset (already removed in `application.properties`; do not re-add) |
| Duplicate code error (409) when creating hospital/branch/department | Codes are unique in scope | Pick another code; branch codes are unique per hospital, department codes per branch |
| `Schema-validation: wrong column type` | Entities and SQL schema out of sync | Re-apply the latest `database\schema.sql`; never let Hibernate create tables |
| Backend package fails: `Unable to rename ... jar` | Backend still running and locking `target\mediqueue-1.0.0.jar` | Stop the running backend (Ctrl+C) and rebuild |
| `Port 8080 was already in use` | Another process uses 8080 | Stop it, or set `$env:SERVER_PORT = "8081"` and update the proxy target in `frontend\vite.config.js` |
| `Port 5173 is already in use` | Another Vite instance running | Stop it or change `server.port` in `vite.config.js` |
| PowerShell: `running scripts is disabled on this system` | Execution policy | `powershell -ExecutionPolicy Bypass -File .\database\setup-database.ps1` |
| Web page suddenly returns to `/login` | Token expired (15 min) or was revoked/account disabled → automatic sign-out | Sign in again |
| Login shows `Invalid email or password.` | Wrong credentials | Check the demo accounts table; passwords are case-sensitive |
| Login shows `This account has been disabled...` | Administrator disabled the account | Ask an administrator to re-enable it |
| `JAVA_HOME` / Java version error | Java < 21 | Install JDK 21 and confirm `java -version` shows 21.x |

---

## Security notes

- Passwords are stored only as **BCrypt** hashes; login returns the same message for unknown
  emails and wrong passwords. Failed logins are still audited (outside the login transaction).
- JWTs are signed with **HS256** using `JWT_SECRET` from the environment, carry `jti`, `uid`, `role`,
  expire after `JWT_EXPIRATION_MS`, and are validated for issuer and signature on every request.
- Logout adds the token's `jti` to a Redis denylist keyed `auth:denylist:<jti>` with a TTL equal to
  the remaining token lifetime. Disabled accounts are rejected on the next request even if their
  token has not expired.
- Role authorization is enforced twice: URL rules in `SecurityConfig` (`/api/admin/**` → ADMIN,
  `/api/patients/**` → PATIENT, everything else authenticated) and `@PreAuthorize` on controllers,
  plus route guards in the React app for UX. The frontend never decides access on its own.
- DTO validation (`jakarta.validation`) runs before business logic; `GlobalExceptionHandler` maps
  every error to a consistent JSON body without leaking stack traces.
- Audit entries record actor, action, entity, JSON details and client IP (`X-Forwarded-For` first
  hop) for every authentication and account-management event.
- No secrets are committed: `DB_PASSWORD` and `JWT_SECRET` are environment variables; demo account
  passwords in `sample-data.sql` are for local development only.
- The patient catalog exposes only professional details (name, specialization, fee, duration,
  schedule) — never doctor emails, phone numbers or login data. Disabled hospitals, branches,
  departments and doctors are hidden from the catalog immediately.
- Removing a doctor detaches their audit-log rows (`audit_logs.user_id = NULL`) before deleting the
  login account, keeping the audit trail intact.
- Appointments are scoped on the server: patients only list/cancel/reschedule their own
  appointments (`/api/patients/me/appointments`), doctors only list/update appointments belonging
  to their own profile (`/api/doctor/appointments`, unknown or foreign id → 404), and reception
  endpoints require `RECEPTIONIST`. Every booking path re-validates the doctor/schedule/slot on
  the server — the slot grid shown in the UI is never trusted.
- The database partial unique index `uq_appointments_active_slot` is the final arbiter against
  double-booking; conflicting inserts surface as `409` instead of corrupting schedules.
- Reception patient lookup returns only `patientId`, `fullName`, `email`, `phone` — the minimum
  needed to identify a patient for booking.
- **QR codes (Phase 5):** payloads are signed with HMAC-SHA256 using keys derived from
  `QR_SIGNING_KEY` (env var `app.qr.signing-key`), falling back to `JWT_SECRET`; the effective key
  must be at least 32 characters or the backend refuses to start. No QR secret or hash is stored
  in PostgreSQL, so a database leak alone cannot forge QR passes. Verification recomputes both
  HMACs and compares with `MessageDigest.isEqual` (constant-time) before touching the database;
  malformed or tampered payloads are rejected with `400`. QR passes are only returned for
  `WAITING` tokens owned by the requesting patient (or to reception staff) and disappear after
  check-in. One-time use is enforced by the unique `check_ins.token_id` constraint (races surface
  as `409`), check-in is limited to the token's date, and each token is scoped to the requesting
  patient/doctor on the server.
- The public kiosk endpoint requires no authentication, but its response deliberately contains
  only the token number, doctor, department, branch, hospital, date, time and status — never the
  patient's name, phone, id or appointment details. Kiosk check-ins are audited anonymously
  (`user_id = NULL`, `method = KIOSK_QR`) with the client IP.
- Walk-in tokens can only be issued by reception and re-validate the patient, doctor, schedule
  hours for today and the doctor's daily token capacity on the server.
- **Real-time queue (Phase 6):** every queue action is authorised on the server by role (`DOCTOR`
  for their own queue, `RECEPTIONIST` for any visible enabled doctor) and restricted to **today's**
  queue in the server clock (other dates are read-only with all capability flags `false`). Each
  transition locks the doctor row (`SELECT … FOR UPDATE`) inside one transaction, so concurrent
  call/recall/skip/complete requests are serialised and races surface as `409` conflicts.
- WebSocket (STOMP) at `/ws`: `CONNECT` accepts an optional `Authorization: Bearer <jwt>`; when a
  header is present it must pass the same signature/expiry validation, the Redis `jti` denylist and
  the enabled-account check, otherwise the server answers with a STOMP `ERROR` frame and closes the
  session. `SUBSCRIBE` is allow-listed to `^/topic/queue/\d+/\d{4}-\d{2}-\d{2}$` — no other
  destination can be read, and the server sends nothing to `/app` destinations.
- Broadcast payloads (`QueueSnapshot` / `QueueBoardItem`) and the public `/api/kiosk/queue/**`
  responses are privacy-safe: token number, sequence number, called flag/timestamps, call count,
  counter totals and the last event's type/token/time — never patient names, phones, emails, ids,
  appointment ids or free-text skip reasons. Patient names and phones are returned only to the
  doctor/reception endpoints (JWT-protected) and to a patient's own
  `/api/patients/me/tokens/{id}/queue` (ownership enforced; another patient's token → `404`).
- Every queue transition writes a `queue_events` row (actor, actor role, from/to status, note) and
  an `audit_logs` row in the same transaction as the `queue_tokens` update; completing a
  consultation also audits `APPOINTMENT_COMPLETED` when it closes a linked `BOOKED` appointment.
- Redis is used only for fan-out (channel `mediqueue:queue:updates`) and a short-lived
  latest-snapshot cache (`mediqueue:queue:latest:{doctorId}:{date}`, 15-minute TTL); PostgreSQL
  stays authoritative. If Redis is unreachable the broadcast falls back to local delivery so the
  live queue keeps working; set `QUEUE_REDIS_BROADCAST_ENABLED=false` to disable Redis fan-out.
- **Notifications (Phase 7):** every `/api/notifications/**` endpoint requires authentication and
  resolves rows from the authenticated user's email on the server — queries are filtered by
  `user_id`, so one account can never list, read or mark another account's notifications
  (a foreign id returns `404 Notification not found.` rather than leaking its existence).
  Notification generation runs inside the same transaction as the triggering action and skips
  null or disabled recipients (disabled receptionists receive neither kiosk check-in nor
  slot-released alerts). Titles/messages are length-capped before insert, and reminder/near-turn
  rows are deduped by the unique `(user_id, dedupe_key)` index, so retries and concurrent triggers
  cannot duplicate them. Links are server-generated internal paths and the React page only
  navigates to links starting with a single `/` (never `//` or an external URL). Notification text
  never includes credentials or QR payloads. No external SMS/WhatsApp gateway is called; both
  notification read actions are audited with the actor and client IP.
- **Laboratory & pharmacy service queues (Phase 8):** URL rules in `SecurityConfig` restrict
  `/api/lab/**` to `LAB_STAFF`, `/api/pharmacy/**` to `PHARMACY_STAFF`,
  `/api/doctor/service-orders/**` to `DOCTOR` and `/api/patients/me/service-tokens` to `PATIENT`
  (plus `@PreAuthorize` on every controller). The service also checks `queue.serviceType` against
  the URL scope, so a lab token can never operate a pharmacy counter even by guessing its id
  (wrong type → `404 Service queue not found.`, disabled/hidden facility → `400 This service queue
  is not available for live queue actions.`).
- Doctors can raise service orders only for patients who have an appointment with them, in their
  own branch, for an enabled visible counter of the requested type; disabled patient accounts are
  rejected. Staff actions are transactional and lock the `service_queues` row
  (`SELECT … FOR UPDATE`), so concurrent call/recall/skip/start/complete requests are serialised
  and races surface as `400`/`409` conflicts. Actions are today-only in the server clock; viewing
  another date is read-only.
- The two anonymous endpoints (`GET /api/kiosk/service-queue/queues` and
  `GET /api/kiosk/service-queue/{queueId}`) return only counter metadata and a privacy-safe
  snapshot (token numbers, call flags/timestamps/counts, queue totals) — never patient names,
  phones, emails, ids, ordering doctors, notes or close reasons. Staff consoles (JWT-protected)
  are the only place where patient details are shown.
- STOMP `SUBSCRIBE` is allow-listed to `^/topic/queue/\d+/\d{4}-\d{2}-\d{2}$` and
  `^/topic/service-queue/\d+/\d{4}-\d{2}-\d{2}$`; the service-queue snapshot
  (`SERVICE_QUEUE_UPDATED`) carries only token numbers and totals. Redis is used only for fan-out
  (channel `mediqueue:service-queue:updates`) and a 15-minute latest-snapshot cache
  (`mediqueue:service-queue:latest:{queueId}:{date}`); PostgreSQL stays authoritative and a Redis
  failure falls back to local delivery. All seven service actions (issue, call, recall, skip,
  start, complete, cancel) write `audit_logs` rows and the six patient-facing events write
  persisted notifications with the same transaction as the state change.
- **Phase 9 — privacy & least privilege:** caregiver details are optional metadata attached to the
  patient's own appointment; `caregiverPhone` is returned only on the patient's own appointment
  responses and is **never written to `audit_logs`** (audit details carry `caregiverName` and
  `caregiverRelationship` only). Analytics is restricted to `ADMIN` at both the URL rule and
  `@PreAuthorize` layers; the overview aggregates contain counts and operational durations only —
  no patient names, phones, emails or caregiver data. Every overview read is audited as
  `ANALYTICS_VIEWED` with the requested range. Multilingual text is static bundled dictionaries,
  there is no HTML injection (`t()` interpolates plain strings only), and voice announcements use
  only token numbers and doctor/counter names already shown on the public displays. Preferences
  live in `localStorage` and hold no sensitive data.
- **Production guidance (Phase 10):** terminate HTTPS at a reverse proxy (Nginx/IIS) with TLS
  certificates (WebSocket upgrades use `wss://`), serve `frontend\dist` over HTTPS, set strong
  random `JWT_SECRET` and `QR_SIGNING_KEY` values in the deployment environment, and restrict CORS
  origins to the deployed frontend URL (the STOMP handshake uses the same allowed-origin list).
  For multiple backend instances, point every instance at the same Redis so doctor-queue and
  service-queue broadcasts fan out through the `mediqueue:queue:updates` and
  `mediqueue:service-queue:updates` channels. QR passes are bearer credentials for
  check-in — keep HTTPS everywhere so they cannot be intercepted in transit, and rotate
  `QR_SIGNING_KEY` if a signing key is ever exposed.

---

## Phase 10 — Testing, deployment & documentation (complete)

Phase 10 is the final phase. It added no new runtime features; it proved the existing ones,
prepared deployment and produced the documentation set.

**Deliverables**

| Deliverable | Location | Notes |
|---|---|---|
| Deployment configuration | `backend/src/main/resources/application-prod.properties`, `deploy/` | `prod` profile with env-driven secrets, Swagger UI / `/v3/api-docs` disabled, Actuator health only; nginx TLS + SPA fallback + `/api` and `/ws` proxy; systemd unit; env template with no real secrets |
| Release build script | `scripts/build-release.ps1` | Builds the backend jar (`mediqueue-1.0.0.jar`) and frontend `dist/` into `release/` |
| Deployment guide | `docs/deployment.md` | Build, database provisioning, production config, HTTPS/WebSocket proxy, Redis/PostgreSQL operations, smoke tests, backups, security checklist |
| Final UML & architecture diagrams | `docs/diagrams/` (7 diagrams, SVG + PNG) and `docs/architecture/README.md` | System architecture, module & layer view, use case, ER (15 tables / 30 FKs), booking → check-in → queue sequence, service-order sequence, deployment view |
| Project report | `docs/report/MediQueue-Project-Report.md` → `.docx` | Final report rebuilt as DOCX: 43 pages, 12,363 words, 29 tables, 7 embedded diagrams, Word TOC with page numbers |
| Presentation deck | `docs/presentation/MediQueue-Presentation.pptx` | 19 slides (1280×720), 7 diagrams, editable native bar chart of tests per class, printed data values throughout |
| Live end-to-end script | `scripts/e2e-smoke.mjs` | 79 checks across 15 sections and all six roles: REST + real anonymous STOMP, privacy assertions, RBAC 403s, analytics 400 validation, logout revocation |

**Final verification record (16 December 2026)**

| Check | Command | Result |
|---|---|---|
| Backend regression | `cd backend` → `.\mvnw.cmd test` | **Tests run: 328, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS** (7 min 09 s; 32 classes = 270 unit tests in 23 classes + 58 integration tests in 9 classes) |
| Frontend production build | `cd frontend` → `npm run build` | Vite 8 build succeeded in **527 ms**; `index.html` 0.83 kB, CSS 45.38 kB (gzip 8.58 kB), JS 691.90 kB (gzip 178.43 kB) |
| Live end-to-end pass | `node scripts/e2e-smoke.mjs` (backend + frontend + Redis running, seeded DB) | **79 passed, 0 failed** across 15 sections and six roles (first run 76 / 79 → three script expectation fixes; no production code changed) |
| Post-run cleanup | — | Database restored to the seed baseline, Redis flushed (`DBSIZE 0`), backend / frontend / Redis stopped (ports 8080, 5173, 6379 free) |

**Notes**

- Swagger UI and OpenAPI docs stay available in local development only; the `prod` profile disables
  both (`springdoc.swagger-ui.enabled=false`, `springdoc.api-docs.enabled=false`).
- No AI/ML was introduced in this phase (or any earlier phase); all analytics, reminders and queue
  behaviour remain deterministic SQL, state machines and scheduled jobs.
- Secrets (`DB_PASSWORD`, `JWT_SECRET`, `QR_SIGNING_KEY`) are supplied only through environment
  variables or the deployment environment file; no real secrets are committed. Demo passwords in
  `database/sample-data.sql` are fictional local-development credentials only.

---

## Project complete

MediQueue is complete through Phase 10: a runnable modular-monolith backend (Spring Boot 3.5 /
Java 21), a React 19 SPA with accessibility and multilingual layers, PostgreSQL as the single system
of record, Redis for coordination only, 328 automated backend tests, a 79-check live end-to-end
script, deployment assets, seven diagrams, eight API reference documents, the final project report
and the presentation deck — all delivered with no AI/ML and fictional sample data.

