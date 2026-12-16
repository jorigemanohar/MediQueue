-- =============================================================================
-- MediQueue - PostgreSQL schema (database: mediqueue_db)
-- =============================================================================
-- This file is the authoritative schema. Hibernate runs with ddl-auto=validate,
-- so the SQL here and the JPA entities must stay in sync.
--
-- Apply with:
--   .\database\setup-database.ps1 -ApplySchema
-- or directly:
--   psql -U mediqueue -d mediqueue_db -f database\schema.sql
--
-- Contents:
--   Phase 2 : users, patients, audit_logs
--   Phase 3 : hospitals, branches, departments, doctors, doctor_schedules
--   Phase 4 : appointments
--   Phase 5 : queue_tokens, check_ins
--   Phase 6 : queue_tokens call/consultation columns + queue_events
--   Phase 7 : notifications
--   Phase 8 : service_queues, service_tokens + notification type extension
-- =============================================================================

-- -----------------------------------------------------------------------------
-- Phase 2: Authentication & user management
-- -----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS users (
    id            BIGSERIAL     PRIMARY KEY,
    email         VARCHAR(254)  NOT NULL,
    password_hash VARCHAR(100)  NOT NULL,
    full_name     VARCHAR(120)  NOT NULL,
    phone         VARCHAR(20),
    role          VARCHAR(30)   NOT NULL,
    enabled       BOOLEAN       NOT NULL DEFAULT TRUE,
    last_login_at TIMESTAMPTZ,
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT chk_users_role CHECK (role IN ('PATIENT', 'DOCTOR', 'RECEPTIONIST', 'ADMIN', 'LAB_STAFF', 'PHARMACY_STAFF')),
    CONSTRAINT chk_users_email_format CHECK (email = lower(email) AND email ~ '^[^@\s]+@[^@\s]+\.[^@\s]+$'),
    CONSTRAINT chk_users_full_name CHECK (length(btrim(full_name)) > 0),
    CONSTRAINT chk_users_phone CHECK (phone IS NULL OR phone ~ '^[0-9+() -]{7,20}$')
);

CREATE INDEX IF NOT EXISTS idx_users_role ON users (role);

CREATE TABLE IF NOT EXISTS patients (
    id                      BIGSERIAL    PRIMARY KEY,
    user_id                 BIGINT       NOT NULL,
    date_of_birth           DATE,
    gender                  VARCHAR(20),
    blood_group             VARCHAR(5),
    address                 VARCHAR(500),
    emergency_contact_name  VARCHAR(120),
    emergency_contact_phone VARCHAR(20),
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_patients_user UNIQUE (user_id),
    CONSTRAINT fk_patients_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT chk_patients_gender CHECK (gender IS NULL OR gender IN ('MALE', 'FEMALE', 'OTHER')),
    CONSTRAINT chk_patients_blood_group CHECK (blood_group IS NULL OR blood_group IN ('A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-'))
);

CREATE TABLE IF NOT EXISTS audit_logs (
    id          BIGSERIAL    PRIMARY KEY,
    user_id     BIGINT,
    action      VARCHAR(80)  NOT NULL,
    entity_type VARCHAR(60),
    entity_id   VARCHAR(60),
    details     VARCHAR(4000),
    ip_address  VARCHAR(45),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT fk_audit_logs_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_audit_logs_user_id ON audit_logs (user_id);
CREATE INDEX IF NOT EXISTS idx_audit_logs_action ON audit_logs (action);
CREATE INDEX IF NOT EXISTS idx_audit_logs_created_at ON audit_logs (created_at DESC);

-- -----------------------------------------------------------------------------
-- Phase 3: Hospitals, branches, departments, doctors & schedules
-- -----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hospitals (
    id          BIGSERIAL     PRIMARY KEY,
    name        VARCHAR(150)  NOT NULL,
    code        VARCHAR(20)   NOT NULL,
    description VARCHAR(1000),
    address     VARCHAR(500),
    city        VARCHAR(100),
    state       VARCHAR(100),
    phone       VARCHAR(20),
    email       VARCHAR(254),
    enabled     BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_hospitals_code UNIQUE (code),
    CONSTRAINT chk_hospitals_code CHECK (code = upper(code) AND code ~ '^[A-Z0-9-]{2,20}$'),
    CONSTRAINT chk_hospitals_name CHECK (length(btrim(name)) > 0),
    CONSTRAINT chk_hospitals_phone CHECK (phone IS NULL OR phone ~ '^[0-9+() -]{7,20}$')
);

CREATE TABLE IF NOT EXISTS branches (
    id          BIGSERIAL     PRIMARY KEY,
    hospital_id BIGINT        NOT NULL,
    name        VARCHAR(150)  NOT NULL,
    code        VARCHAR(20)   NOT NULL,
    address     VARCHAR(500),
    city        VARCHAR(100),
    state       VARCHAR(100),
    phone       VARCHAR(20),
    email       VARCHAR(254),
    enabled     BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_branches_hospital_code UNIQUE (hospital_id, code),
    CONSTRAINT fk_branches_hospital FOREIGN KEY (hospital_id) REFERENCES hospitals (id) ON DELETE CASCADE,
    CONSTRAINT chk_branches_code CHECK (code = upper(code) AND code ~ '^[A-Z0-9-]{2,20}$'),
    CONSTRAINT chk_branches_name CHECK (length(btrim(name)) > 0),
    CONSTRAINT chk_branches_phone CHECK (phone IS NULL OR phone ~ '^[0-9+() -]{7,20}$')
);

CREATE INDEX IF NOT EXISTS idx_branches_hospital_id ON branches (hospital_id);

CREATE TABLE IF NOT EXISTS departments (
    id          BIGSERIAL     PRIMARY KEY,
    branch_id   BIGINT        NOT NULL,
    name        VARCHAR(120)  NOT NULL,
    code        VARCHAR(20)   NOT NULL,
    description VARCHAR(1000),
    enabled     BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_departments_branch_code UNIQUE (branch_id, code),
    CONSTRAINT fk_departments_branch FOREIGN KEY (branch_id) REFERENCES branches (id) ON DELETE CASCADE,
    CONSTRAINT chk_departments_code CHECK (code = upper(code) AND code ~ '^[A-Z0-9-]{2,20}$'),
    CONSTRAINT chk_departments_name CHECK (length(btrim(name)) > 0)
);

CREATE INDEX IF NOT EXISTS idx_departments_branch_id ON departments (branch_id);

CREATE TABLE IF NOT EXISTS doctors (
    id                           BIGSERIAL     PRIMARY KEY,
    user_id                      BIGINT        NOT NULL,
    department_id                BIGINT        NOT NULL,
    specialization               VARCHAR(150)  NOT NULL,
    qualification                VARCHAR(200),
    registration_number          VARCHAR(60),
    experience_years             INTEGER       NOT NULL DEFAULT 0,
    consultation_fee             NUMERIC(10,2) NOT NULL DEFAULT 0,
    consultation_duration_minutes INTEGER      NOT NULL DEFAULT 15,
    bio                          VARCHAR(1000),
    enabled                      BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at                   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at                   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_doctors_user UNIQUE (user_id),
    CONSTRAINT fk_doctors_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_doctors_department FOREIGN KEY (department_id) REFERENCES departments (id) ON DELETE RESTRICT,
    CONSTRAINT chk_doctors_experience CHECK (experience_years BETWEEN 0 AND 70),
    CONSTRAINT chk_doctors_fee CHECK (consultation_fee >= 0),
    CONSTRAINT chk_doctors_duration CHECK (consultation_duration_minutes BETWEEN 5 AND 120)
);

CREATE INDEX IF NOT EXISTS idx_doctors_department_id ON doctors (department_id);
CREATE INDEX IF NOT EXISTS idx_doctors_enabled ON doctors (enabled);

CREATE TABLE IF NOT EXISTS doctor_schedules (
    id                     BIGSERIAL   PRIMARY KEY,
    doctor_id              BIGINT      NOT NULL,
    day_of_week            INTEGER     NOT NULL,
    start_time             TIME        NOT NULL,
    end_time               TIME        NOT NULL,
    slot_duration_minutes  INTEGER     NOT NULL DEFAULT 15,
    max_tokens             INTEGER     NOT NULL DEFAULT 20,
    enabled                BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_doctor_schedules_slot UNIQUE (doctor_id, day_of_week, start_time),
    CONSTRAINT fk_doctor_schedules_doctor FOREIGN KEY (doctor_id) REFERENCES doctors (id) ON DELETE CASCADE,
    CONSTRAINT chk_doctor_schedules_day CHECK (day_of_week BETWEEN 1 AND 7),
    CONSTRAINT chk_doctor_schedules_time CHECK (end_time > start_time),
    CONSTRAINT chk_doctor_schedules_slot_duration CHECK (slot_duration_minutes BETWEEN 5 AND 120),
    CONSTRAINT chk_doctor_schedules_max_tokens CHECK (max_tokens BETWEEN 1 AND 200)
);

CREATE INDEX IF NOT EXISTS idx_doctor_schedules_doctor_id ON doctor_schedules (doctor_id);

CREATE TABLE IF NOT EXISTS appointments (
    id                  BIGSERIAL    PRIMARY KEY,
    patient_id          BIGINT       NOT NULL,
    doctor_id           BIGINT       NOT NULL,
    schedule_id         BIGINT,
    appointment_date    DATE         NOT NULL,
    start_time          TIME         NOT NULL,
    end_time            TIME         NOT NULL,
    status              VARCHAR(20)  NOT NULL DEFAULT 'BOOKED',
    reason              VARCHAR(500),
    cancellation_reason VARCHAR(500),
    cancelled_at        TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT fk_appointments_patient FOREIGN KEY (patient_id) REFERENCES patients (id) ON DELETE RESTRICT,
    CONSTRAINT fk_appointments_doctor FOREIGN KEY (doctor_id) REFERENCES doctors (id) ON DELETE RESTRICT,
    CONSTRAINT fk_appointments_schedule FOREIGN KEY (schedule_id) REFERENCES doctor_schedules (id) ON DELETE SET NULL,
    CONSTRAINT chk_appointments_status CHECK (status IN ('BOOKED', 'COMPLETED', 'CANCELLED', 'NO_SHOW')),
    CONSTRAINT chk_appointments_time CHECK (end_time > start_time)
);

CREATE INDEX IF NOT EXISTS idx_appointments_patient_id ON appointments (patient_id);
CREATE INDEX IF NOT EXISTS idx_appointments_doctor_date ON appointments (doctor_id, appointment_date);
CREATE INDEX IF NOT EXISTS idx_appointments_date ON appointments (appointment_date);

-- One active (BOOKED) appointment per doctor, date and slot start.
-- Cancelled / completed / no-show rows are kept for history and do not block the slot.
CREATE UNIQUE INDEX IF NOT EXISTS uq_appointments_active_slot
    ON appointments (doctor_id, appointment_date, start_time)
    WHERE status = 'BOOKED';

CREATE TABLE IF NOT EXISTS queue_tokens (
    id               BIGSERIAL     PRIMARY KEY,
    sequence_number  INTEGER       NOT NULL,
    token_number     VARCHAR(20)   NOT NULL,
    token_date       DATE          NOT NULL,
    source           VARCHAR(20)   NOT NULL DEFAULT 'APPOINTMENT',
    appointment_id   BIGINT,
    patient_id       BIGINT        NOT NULL,
    doctor_id        BIGINT        NOT NULL,
    status           VARCHAR(20)   NOT NULL DEFAULT 'WAITING',
    checked_in_at    TIMESTAMPTZ,
    closed_at        TIMESTAMPTZ,
    close_reason     VARCHAR(200),
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_queue_tokens_daily_number UNIQUE (doctor_id, token_date, token_number),
    CONSTRAINT uq_queue_tokens_daily_sequence UNIQUE (doctor_id, token_date, sequence_number),
    CONSTRAINT fk_queue_tokens_appointment FOREIGN KEY (appointment_id) REFERENCES appointments (id) ON DELETE SET NULL,
    CONSTRAINT fk_queue_tokens_patient FOREIGN KEY (patient_id) REFERENCES patients (id) ON DELETE RESTRICT,
    CONSTRAINT fk_queue_tokens_doctor FOREIGN KEY (doctor_id) REFERENCES doctors (id) ON DELETE RESTRICT,
    CONSTRAINT chk_queue_tokens_source CHECK (source IN ('APPOINTMENT', 'WALK_IN')),
    CONSTRAINT chk_queue_tokens_status CHECK (status IN ('WAITING', 'CHECKED_IN', 'IN_CONSULTATION', 'COMPLETED', 'CANCELLED', 'NO_SHOW', 'SKIPPED')),
    CONSTRAINT chk_queue_tokens_sequence CHECK (sequence_number > 0)
);

CREATE INDEX IF NOT EXISTS idx_queue_tokens_patient_date ON queue_tokens (patient_id, token_date DESC);
CREATE INDEX IF NOT EXISTS idx_queue_tokens_doctor_date ON queue_tokens (doctor_id, token_date);
CREATE INDEX IF NOT EXISTS idx_queue_tokens_status ON queue_tokens (status);

-- At most one active (non-cancelled) token per appointment. Voided tokens stay as history.
CREATE UNIQUE INDEX IF NOT EXISTS uq_queue_tokens_active_appointment
    ON queue_tokens (appointment_id)
    WHERE appointment_id IS NOT NULL AND status <> 'CANCELLED';

CREATE TABLE IF NOT EXISTS check_ins (
    id              BIGSERIAL    PRIMARY KEY,
    token_id        BIGINT       NOT NULL,
    appointment_id  BIGINT,
    patient_id      BIGINT       NOT NULL,
    doctor_id       BIGINT       NOT NULL,
    method          VARCHAR(24)  NOT NULL,
    checked_in_by   BIGINT,
    checked_in_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_check_ins_token UNIQUE (token_id),
    CONSTRAINT fk_check_ins_token FOREIGN KEY (token_id) REFERENCES queue_tokens (id) ON DELETE CASCADE,
    CONSTRAINT fk_check_ins_appointment FOREIGN KEY (appointment_id) REFERENCES appointments (id) ON DELETE SET NULL,
    CONSTRAINT fk_check_ins_patient FOREIGN KEY (patient_id) REFERENCES patients (id) ON DELETE RESTRICT,
    CONSTRAINT fk_check_ins_doctor FOREIGN KEY (doctor_id) REFERENCES doctors (id) ON DELETE RESTRICT,
    CONSTRAINT fk_check_ins_user FOREIGN KEY (checked_in_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_check_ins_method CHECK (method IN ('RECEPTION_QR', 'RECEPTION_MANUAL', 'KIOSK_QR', 'WALK_IN'))
);

CREATE INDEX IF NOT EXISTS idx_check_ins_doctor_time ON check_ins (doctor_id, checked_in_at DESC);
CREATE INDEX IF NOT EXISTS idx_check_ins_patient_id ON check_ins (patient_id);

-- -----------------------------------------------------------------------------
-- Phase 6: Real-time queue management (live queue call / consultation tracking)
-- -----------------------------------------------------------------------------
-- Additive columns on queue_tokens. ADD COLUMN IF NOT EXISTS keeps the script
-- idempotent for databases created before Phase 6.
ALTER TABLE queue_tokens ADD COLUMN IF NOT EXISTS called_at TIMESTAMPTZ;
ALTER TABLE queue_tokens ADD COLUMN IF NOT EXISTS call_count INTEGER NOT NULL DEFAULT 0;
ALTER TABLE queue_tokens ADD COLUMN IF NOT EXISTS consultation_started_at TIMESTAMPTZ;
ALTER TABLE queue_tokens ADD COLUMN IF NOT EXISTS consultation_completed_at TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS idx_queue_tokens_doctor_date_status ON queue_tokens (doctor_id, token_date, status);

-- Append-only log of live-queue state changes per doctor per day. Used by the
-- doctor/reception live boards and the public "now serving" display. Rows are
-- deleted with their token or doctor (history lives in audit_logs too).
CREATE TABLE IF NOT EXISTS queue_events (
    id               BIGSERIAL     PRIMARY KEY,
    doctor_id        BIGINT        NOT NULL,
    token_id         BIGINT        NOT NULL,
    patient_id       BIGINT,
    token_date       DATE          NOT NULL,
    event_type       VARCHAR(30)   NOT NULL,
    token_number     VARCHAR(20)   NOT NULL,
    sequence_number  INTEGER       NOT NULL,
    actor_id         BIGINT,
    actor_role       VARCHAR(30),
    from_status      VARCHAR(20),
    to_status        VARCHAR(20),
    note             VARCHAR(300),
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT fk_queue_events_doctor FOREIGN KEY (doctor_id) REFERENCES doctors (id) ON DELETE CASCADE,
    CONSTRAINT fk_queue_events_token FOREIGN KEY (token_id) REFERENCES queue_tokens (id) ON DELETE CASCADE,
    CONSTRAINT fk_queue_events_patient FOREIGN KEY (patient_id) REFERENCES patients (id) ON DELETE SET NULL,
    CONSTRAINT fk_queue_events_actor FOREIGN KEY (actor_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_queue_events_type CHECK (event_type IN (
        'TOKEN_CALLED', 'TOKEN_RECALLED', 'TOKEN_SKIPPED', 'CONSULTATION_STARTED', 'CONSULTATION_COMPLETED')),
    CONSTRAINT chk_queue_events_sequence CHECK (sequence_number > 0)
);

CREATE INDEX IF NOT EXISTS idx_queue_events_doctor_date ON queue_events (doctor_id, token_date, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_queue_events_token_id ON queue_events (token_id);

-- -----------------------------------------------------------------------------
-- Phase 7: Notifications (persisted in-app notification centre)
-- -----------------------------------------------------------------------------
-- One row per notification addressed to one user. Rows are generated by real
-- appointment, token and queue events (rule-based, in the same transaction as
-- the event). dedupe_key is non-null only for repeatable events that must fire
-- once per key (approaching-turn alerts and day-before appointment reminders);
-- PostgreSQL treats NULLs as distinct, so ordinary notifications have no key.
CREATE TABLE IF NOT EXISTS notifications (
    id          BIGSERIAL     PRIMARY KEY,
    user_id     BIGINT        NOT NULL,
    type        VARCHAR(40)   NOT NULL,
    title       VARCHAR(160)  NOT NULL,
    message     VARCHAR(600)  NOT NULL,
    link        VARCHAR(200),
    entity_type VARCHAR(40),
    entity_id   VARCHAR(60),
    dedupe_key  VARCHAR(160),
    is_read     BOOLEAN       NOT NULL DEFAULT FALSE,
    read_at     TIMESTAMPTZ,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT chk_notifications_type CHECK (type IN (
        'WELCOME', 'APPOINTMENT_BOOKED', 'APPOINTMENT_RESCHEDULED', 'APPOINTMENT_REMINDER',
        'APPOINTMENT_CANCELLED', 'APPOINTMENT_COMPLETED', 'APPOINTMENT_NO_SHOW',
        'TOKEN_ISSUED', 'TOKEN_CHECKED_IN', 'KIOSK_CHECK_IN', 'QUEUE_NEAR_TURN',
        'TOKEN_CALLED', 'TOKEN_RECALLED', 'TOKEN_SKIPPED',
        'CONSULTATION_STARTED', 'CONSULTATION_COMPLETED',
        'SERVICE_TOKEN_ISSUED', 'SERVICE_TOKEN_CALLED', 'SERVICE_TOKEN_RECALLED',
        'SERVICE_TOKEN_SKIPPED', 'SERVICE_TOKEN_COMPLETED', 'SERVICE_TOKEN_CANCELLED')),
    CONSTRAINT chk_notifications_read CHECK (
        (is_read = FALSE AND read_at IS NULL) OR (is_read = TRUE AND read_at IS NOT NULL)),
    CONSTRAINT chk_notifications_title CHECK (length(btrim(title)) > 0),
    CONSTRAINT chk_notifications_message CHECK (length(btrim(message)) > 0)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_notifications_dedupe ON notifications (user_id, dedupe_key);
CREATE INDEX IF NOT EXISTS idx_notifications_user_created ON notifications (user_id, created_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_notifications_user_unread ON notifications (user_id, is_read);

-- -----------------------------------------------------------------------------
-- Phase 8: Laboratory & pharmacy service queues
-- -----------------------------------------------------------------------------
-- service_queues: one independent service counter per branch and service type
-- (LABORATORY or PHARMACY). avg_service_minutes drives the patient wait estimate.
-- service_tokens: one row per service token (L-### laboratory, P-### pharmacy)
-- issued by a doctor for a patient and dated to the day it was ordered.
-- Status flow: WAITING -> CALLED -> IN_SERVICE -> COMPLETED, plus SKIPPED (called
-- patient did not respond) and CANCELLED (closed by service staff at the counter).
CREATE TABLE IF NOT EXISTS service_queues (
    id                   BIGSERIAL     PRIMARY KEY,
    branch_id            BIGINT        NOT NULL,
    service_type         VARCHAR(20)   NOT NULL,
    name                 VARCHAR(120)  NOT NULL,
    code                 VARCHAR(20)   NOT NULL,
    description          VARCHAR(500),
    avg_service_minutes  INTEGER       NOT NULL DEFAULT 10,
    enabled              BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_service_queues_branch_code UNIQUE (branch_id, code),
    CONSTRAINT fk_service_queues_branch FOREIGN KEY (branch_id) REFERENCES branches (id) ON DELETE CASCADE,
    CONSTRAINT chk_service_queues_type CHECK (service_type IN ('LABORATORY', 'PHARMACY')),
    CONSTRAINT chk_service_queues_code CHECK (code = upper(code) AND code ~ '^[A-Z0-9-]{2,20}$'),
    CONSTRAINT chk_service_queues_name CHECK (length(btrim(name)) > 0),
    CONSTRAINT chk_service_queues_avg_minutes CHECK (avg_service_minutes BETWEEN 1 AND 120)
);

CREATE INDEX IF NOT EXISTS idx_service_queues_branch ON service_queues (branch_id);
CREATE INDEX IF NOT EXISTS idx_service_queues_type ON service_queues (service_type);

CREATE TABLE IF NOT EXISTS service_tokens (
    id                  BIGSERIAL     PRIMARY KEY,
    queue_id            BIGINT        NOT NULL,
    token_date          DATE          NOT NULL,
    sequence_number     INTEGER       NOT NULL,
    token_number        VARCHAR(20)   NOT NULL,
    patient_id          BIGINT        NOT NULL,
    appointment_id      BIGINT,
    doctor_id           BIGINT,
    service_name        VARCHAR(160)  NOT NULL,
    notes               VARCHAR(500),
    status              VARCHAR(20)   NOT NULL DEFAULT 'WAITING',
    called_at           TIMESTAMPTZ,
    call_count          INTEGER       NOT NULL DEFAULT 0,
    service_started_at  TIMESTAMPTZ,
    completed_at        TIMESTAMPTZ,
    closed_at           TIMESTAMPTZ,
    close_reason        VARCHAR(200),
    issued_by           BIGINT,
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_service_tokens_daily_number UNIQUE (queue_id, token_date, token_number),
    CONSTRAINT uq_service_tokens_daily_sequence UNIQUE (queue_id, token_date, sequence_number),
    CONSTRAINT fk_service_tokens_queue FOREIGN KEY (queue_id) REFERENCES service_queues (id) ON DELETE RESTRICT,
    CONSTRAINT fk_service_tokens_patient FOREIGN KEY (patient_id) REFERENCES patients (id) ON DELETE RESTRICT,
    CONSTRAINT fk_service_tokens_appointment FOREIGN KEY (appointment_id) REFERENCES appointments (id) ON DELETE SET NULL,
    CONSTRAINT fk_service_tokens_doctor FOREIGN KEY (doctor_id) REFERENCES doctors (id) ON DELETE SET NULL,
    CONSTRAINT fk_service_tokens_issued_by FOREIGN KEY (issued_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_service_tokens_status CHECK (status IN ('WAITING', 'CALLED', 'IN_SERVICE', 'COMPLETED', 'SKIPPED', 'CANCELLED')),
    CONSTRAINT chk_service_tokens_sequence CHECK (sequence_number > 0),
    CONSTRAINT chk_service_tokens_call_count CHECK (call_count >= 0),
    CONSTRAINT chk_service_tokens_service_name CHECK (length(btrim(service_name)) > 0)
);

CREATE INDEX IF NOT EXISTS idx_service_tokens_queue_date ON service_tokens (queue_id, token_date, status);
CREATE INDEX IF NOT EXISTS idx_service_tokens_patient_created ON service_tokens (patient_id, created_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_service_tokens_doctor ON service_tokens (doctor_id);

-- Extend the notification type check with the Phase 8 service-queue types. The
-- DROP + ADD keeps this script idempotent and migrates databases created in Phase 7.
ALTER TABLE notifications DROP CONSTRAINT IF EXISTS chk_notifications_type;
ALTER TABLE notifications ADD CONSTRAINT chk_notifications_type CHECK (type IN (
    'WELCOME', 'APPOINTMENT_BOOKED', 'APPOINTMENT_RESCHEDULED', 'APPOINTMENT_REMINDER',
    'APPOINTMENT_CANCELLED', 'APPOINTMENT_COMPLETED', 'APPOINTMENT_NO_SHOW',
    'TOKEN_ISSUED', 'TOKEN_CHECKED_IN', 'KIOSK_CHECK_IN', 'QUEUE_NEAR_TURN',
    'TOKEN_CALLED', 'TOKEN_RECALLED', 'TOKEN_SKIPPED',
    'CONSULTATION_STARTED', 'CONSULTATION_COMPLETED',
    'SERVICE_TOKEN_ISSUED', 'SERVICE_TOKEN_CALLED', 'SERVICE_TOKEN_RECALLED',
    'SERVICE_TOKEN_SKIPPED', 'SERVICE_TOKEN_COMPLETED', 'SERVICE_TOKEN_CANCELLED'));

-- -----------------------------------------------------------------------------
-- Phase 9: Accessibility & caregiver-assisted booking
-- -----------------------------------------------------------------------------
-- Optional caregiver details captured when a signed-in patient books with the
-- help of a family member or attendant from the patient portal. Existing rows
-- default to non-assisted bookings, so the ALTERs keep this script idempotent
-- for databases created before Phase 9.
ALTER TABLE appointments ADD COLUMN IF NOT EXISTS assisted_booking BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE appointments ADD COLUMN IF NOT EXISTS caregiver_name VARCHAR(120);
ALTER TABLE appointments ADD COLUMN IF NOT EXISTS caregiver_relationship VARCHAR(60);
ALTER TABLE appointments ADD COLUMN IF NOT EXISTS caregiver_phone VARCHAR(20);

-- DROP + ADD keeps the named constraints idempotent across re-runs.
ALTER TABLE appointments DROP CONSTRAINT IF EXISTS chk_appointments_caregiver;
ALTER TABLE appointments ADD CONSTRAINT chk_appointments_caregiver CHECK (
    assisted_booking = FALSE
    OR (caregiver_name IS NOT NULL AND length(btrim(caregiver_name)) > 0)
);

ALTER TABLE appointments DROP CONSTRAINT IF EXISTS chk_appointments_caregiver_phone;
ALTER TABLE appointments ADD CONSTRAINT chk_appointments_caregiver_phone CHECK (
    caregiver_phone IS NULL OR caregiver_phone ~ '^[0-9+() -]{7,20}$'
);
