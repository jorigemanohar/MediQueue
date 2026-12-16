-- ============================================================================
-- MediQueue - Fictional Sample Data
-- (Phase 2 accounts + Phase 3 care network + Phase 4 appointments + Phase 8 service queues)
-- ----------------------------------------------------------------------------
-- All names, emails, phone numbers and addresses below are fictional and
-- intended for local development / academic demonstration only.
--
-- Demo passwords (BCrypt-hashed below; local development only):
--   admin@mediqueue.test            Admin@1234   (ADMIN)
--   ravi.reception@mediqueue.test   Staff@1234   (RECEPTIONIST)
--   neha.lab@mediqueue.test         Staff@1234   (LAB_STAFF)
--   arjun.pharmacy@mediqueue.test   Staff@1234   (PHARMACY_STAFF)
--   asha.rao@example.com            Patient@1234 (PATIENT)
--   dr.vikram.mehta@mediqueue.test       Doctor@1234 (DOCTOR)
--   dr.sneha.iyer@mediqueue.test         Doctor@1234 (DOCTOR)
--   dr.arjun.nair@mediqueue.test         Doctor@1234 (DOCTOR)
--   dr.kavita.deshmukh@mediqueue.test    Doctor@1234 (DOCTOR)
--   dr.rohan.kulkarni@mediqueue.test     Doctor@1234 (DOCTOR)
--
-- The script is idempotent: it can be re-run without creating duplicates.
-- ============================================================================

-- ---- Staff accounts ----

INSERT INTO users (email, password_hash, full_name, phone, role, enabled)
VALUES
    ('admin@mediqueue.test', '$2a$10$nrioEd4m9fHcVFzQtT7wzeAaLybC9xHFzO6T.pQevD1eiHBdAoJn.', 'Meera Krishnan', '9876500001', 'ADMIN', TRUE),
    ('ravi.reception@mediqueue.test', '$2a$10$Rn1k1k9jolOsyK1NRx4AoODLYQml1E1fA3xfCpyWgMjj8wPf2B116', 'Ravi Deshmukh', '9876500002', 'RECEPTIONIST', TRUE),
    ('neha.lab@mediqueue.test', '$2a$10$Rn1k1k9jolOsyK1NRx4AoODLYQml1E1fA3xfCpyWgMjj8wPf2B116', 'Neha Verma', '9876500003', 'LAB_STAFF', TRUE),
    ('arjun.pharmacy@mediqueue.test', '$2a$10$Rn1k1k9jolOsyK1NRx4AoODLYQml1E1fA3xfCpyWgMjj8wPf2B116', 'Arjun Patel', '9876500004', 'PHARMACY_STAFF', TRUE)
ON CONFLICT (email) DO NOTHING;

-- ---- Patient account + profile ----

INSERT INTO users (email, password_hash, full_name, phone, role, enabled)
VALUES
    ('asha.rao@example.com', '$2a$10$xFLpEy/AfYFBPjtW9Fnv7ugHnYOueC7hm44wTJQfk0tq4KnyqTYRq', 'Asha Rao', '9876543210', 'PATIENT', TRUE)
ON CONFLICT (email) DO NOTHING;

INSERT INTO patients (user_id, date_of_birth, gender, blood_group, address, emergency_contact_name, emergency_contact_phone)
SELECT id, DATE '1995-04-12', 'FEMALE', 'O+', '12 Lake View Road, Pune 411001', 'Ravi Rao', '9876511111'
FROM users
WHERE email = 'asha.rao@example.com'
ON CONFLICT (user_id) DO NOTHING;

-- ============================================================================
-- Phase 3: Fictional hospitals, branches, departments, doctors & schedules
-- ============================================================================

-- ---- Hospitals ----

INSERT INTO hospitals (name, code, description, address, city, state, phone, email, enabled)
VALUES
    ('Sunrise Multispeciality Hospital', 'SUNRISE',
     'A fictional 220-bed multispeciality hospital with two city branches.',
     'Survey 14, Karve Road', 'Pune', 'Maharashtra', '020-4000 1234', 'contact@sunrisehospital.test', TRUE),
    ('Riverside Community Hospital', 'RIVERSIDE',
     'A fictional community hospital focused on general medicine and dermatology.',
     '7 Godavari Bank Road', 'Nashik', 'Maharashtra', '0253-250 7788', 'contact@riversidehospital.test', TRUE)
ON CONFLICT (code) DO NOTHING;

-- ---- Branches ----

INSERT INTO branches (hospital_id, name, code, address, city, state, phone, email, enabled)
SELECT h.id, v.name, v.code, v.address, v.city, v.state, v.phone, v.email, TRUE
FROM hospitals h
JOIN (VALUES
    ('SUNRISE', 'Kothrud Main Branch', 'KOTHRUD', 'Survey 14, Karve Road, Kothrud', 'Pune', 'Maharashtra', '020-4000 1234', 'kothrud@sunrisehospital.test'),
    ('SUNRISE', 'Hinjewadi Branch', 'HINJEWADI', 'Phase 2, Hinjewadi Rajiv Gandhi Infotech Park', 'Pune', 'Maharashtra', '020-4000 5678', 'hinjewadi@sunrisehospital.test'),
    ('RIVERSIDE', 'Nashik Main Branch', 'MAIN', '7 Godavari Bank Road', 'Nashik', 'Maharashtra', '0253-250 7788', 'main@riversidehospital.test')
) AS v(hospital_code, name, code, address, city, state, phone, email)
  ON v.hospital_code = h.code
ON CONFLICT (hospital_id, code) DO NOTHING;

-- ---- Departments ----

INSERT INTO departments (branch_id, name, code, description, enabled)
SELECT b.id, v.name, v.code, v.description, TRUE
FROM branches b
JOIN hospitals h ON h.id = b.hospital_id
JOIN (VALUES
    ('SUNRISE', 'KOTHRUD', 'Cardiology', 'CARDIO', 'Heart and vascular care, including ECG and echocardiography.'),
    ('SUNRISE', 'KOTHRUD', 'General Medicine', 'GENMED', 'Primary care, fever clinics and chronic disease follow-up.'),
    ('SUNRISE', 'KOTHRUD', 'Orthopaedics', 'ORTHO', 'Bone, joint and sports injury care.'),
    ('SUNRISE', 'HINJEWADI', 'General Medicine', 'GENMED', 'Outpatient consultation and preventive health checks.'),
    ('SUNRISE', 'HINJEWADI', 'Paediatrics', 'PEDS', 'Newborn, child and adolescent care.'),
    ('RIVERSIDE', 'MAIN', 'General Medicine', 'GENMED', 'Outpatient consultation and diabetes care.'),
    ('RIVERSIDE', 'MAIN', 'Dermatology', 'DERM', 'Skin, hair and allergy consultations.')
) AS v(hospital_code, branch_code, name, code, description)
  ON v.hospital_code = h.code AND v.branch_code = b.code
ON CONFLICT (branch_id, code) DO NOTHING;

-- ---- Doctor accounts ----

INSERT INTO users (email, password_hash, full_name, phone, role, enabled)
VALUES
    ('dr.vikram.mehta@mediqueue.test', '$2a$10$bGZrjKWSnl3/JR/wy6HKduWqLnJI8EyojBVEcSnexOK15ecPKmTEu', 'Dr. Vikram Mehta', '9876501001', 'DOCTOR', TRUE),
    ('dr.sneha.iyer@mediqueue.test', '$2a$10$bGZrjKWSnl3/JR/wy6HKduWqLnJI8EyojBVEcSnexOK15ecPKmTEu', 'Dr. Sneha Iyer', '9876501002', 'DOCTOR', TRUE),
    ('dr.arjun.nair@mediqueue.test', '$2a$10$bGZrjKWSnl3/JR/wy6HKduWqLnJI8EyojBVEcSnexOK15ecPKmTEu', 'Dr. Arjun Nair', '9876501003', 'DOCTOR', TRUE),
    ('dr.kavita.deshmukh@mediqueue.test', '$2a$10$bGZrjKWSnl3/JR/wy6HKduWqLnJI8EyojBVEcSnexOK15ecPKmTEu', 'Dr. Kavita Deshmukh', '9876501004', 'DOCTOR', TRUE),
    ('dr.rohan.kulkarni@mediqueue.test', '$2a$10$bGZrjKWSnl3/JR/wy6HKduWqLnJI8EyojBVEcSnexOK15ecPKmTEu', 'Dr. Rohan Kulkarni', '9876501005', 'DOCTOR', TRUE)
ON CONFLICT (email) DO NOTHING;

-- ---- Doctor profiles ----

INSERT INTO doctors (user_id, department_id, specialization, qualification, registration_number, experience_years, consultation_fee, consultation_duration_minutes, bio, enabled)
SELECT u.id, d.id, v.specialization, v.qualification, v.registration_number, v.experience_years, v.consultation_fee, v.consultation_duration_minutes, v.bio, TRUE
FROM (VALUES
    ('dr.vikram.mehta@mediqueue.test', 'SUNRISE', 'KOTHRUD', 'CARDIO', 'Cardiology', 'MBBS, MD (Cardiology)', 'MCI-DEMO-1001', 14, 800.00, 20,
     'Fictional senior cardiologist with an interest in preventive heart care.'),
    ('dr.sneha.iyer@mediqueue.test', 'SUNRISE', 'KOTHRUD', 'GENMED', 'General Medicine', 'MBBS, MD (Internal Medicine)', 'MCI-DEMO-1002', 9, 600.00, 15,
     'Fictional physician focused on diabetes and hypertension follow-up.'),
    ('dr.arjun.nair@mediqueue.test', 'SUNRISE', 'KOTHRUD', 'ORTHO', 'Orthopaedics', 'MBBS, MS (Orthopaedics)', 'MCI-DEMO-1003', 11, 700.00, 15,
     'Fictional orthopaedic surgeon with a sports injury practice.'),
    ('dr.kavita.deshmukh@mediqueue.test', 'SUNRISE', 'HINJEWADI', 'PEDS', 'Paediatrics', 'MBBS, DCH', 'MCI-DEMO-1004', 7, 550.00, 15,
     'Fictional paediatrician covering newborn and child health checks.'),
    ('dr.rohan.kulkarni@mediqueue.test', 'RIVERSIDE', 'MAIN', 'GENMED', 'General Medicine', 'MBBS, MD (General Medicine)', 'MCI-DEMO-1005', 6, 500.00, 15,
     'Fictional physician managing outpatient clinics at Riverside.')
) AS v(email, hospital_code, branch_code, dept_code, specialization, qualification, registration_number, experience_years, consultation_fee, consultation_duration_minutes, bio)
JOIN users u ON u.email = v.email
JOIN hospitals h ON h.code = v.hospital_code
JOIN branches b ON b.hospital_id = h.id AND b.code = v.branch_code
JOIN departments d ON d.branch_id = b.id AND d.code = v.dept_code
ON CONFLICT (user_id) DO NOTHING;

-- ---- Doctor schedules (1 = Monday ... 7 = Sunday) ----

INSERT INTO doctor_schedules (doctor_id, day_of_week, start_time, end_time, slot_duration_minutes, max_tokens, enabled)
SELECT dr.id, v.day_of_week, v.start_time::time, v.end_time::time, v.slot_duration_minutes, v.max_tokens, TRUE
FROM (VALUES
    ('dr.vikram.mehta@mediqueue.test', 1, '09:00', '13:00', 20, 12),
    ('dr.vikram.mehta@mediqueue.test', 2, '09:00', '13:00', 20, 12),
    ('dr.vikram.mehta@mediqueue.test', 3, '09:00', '13:00', 20, 12),
    ('dr.vikram.mehta@mediqueue.test', 4, '09:00', '13:00', 20, 12),
    ('dr.vikram.mehta@mediqueue.test', 5, '09:00', '13:00', 20, 12),
    ('dr.vikram.mehta@mediqueue.test', 1, '16:00', '19:00', 20, 9),
    ('dr.vikram.mehta@mediqueue.test', 3, '16:00', '19:00', 20, 9),
    ('dr.vikram.mehta@mediqueue.test', 5, '16:00', '19:00', 20, 9),
    ('dr.sneha.iyer@mediqueue.test', 1, '10:00', '14:00', 15, 16),
    ('dr.sneha.iyer@mediqueue.test', 2, '10:00', '14:00', 15, 16),
    ('dr.sneha.iyer@mediqueue.test', 3, '10:00', '14:00', 15, 16),
    ('dr.sneha.iyer@mediqueue.test', 4, '10:00', '14:00', 15, 16),
    ('dr.sneha.iyer@mediqueue.test', 5, '10:00', '14:00', 15, 16),
    ('dr.sneha.iyer@mediqueue.test', 6, '10:00', '14:00', 15, 16),
    ('dr.arjun.nair@mediqueue.test', 1, '09:30', '13:30', 15, 16),
    ('dr.arjun.nair@mediqueue.test', 3, '09:30', '13:30', 15, 16),
    ('dr.arjun.nair@mediqueue.test', 5, '09:30', '13:30', 15, 16),
    ('dr.arjun.nair@mediqueue.test', 2, '14:00', '18:00', 15, 16),
    ('dr.arjun.nair@mediqueue.test', 4, '14:00', '18:00', 15, 16),
    ('dr.kavita.deshmukh@mediqueue.test', 1, '09:00', '12:00', 15, 12),
    ('dr.kavita.deshmukh@mediqueue.test', 2, '09:00', '12:00', 15, 12),
    ('dr.kavita.deshmukh@mediqueue.test', 3, '09:00', '12:00', 15, 12),
    ('dr.kavita.deshmukh@mediqueue.test', 4, '09:00', '12:00', 15, 12),
    ('dr.kavita.deshmukh@mediqueue.test', 5, '09:00', '12:00', 15, 12),
    ('dr.rohan.kulkarni@mediqueue.test', 1, '09:00', '13:00', 15, 16),
    ('dr.rohan.kulkarni@mediqueue.test', 2, '09:00', '13:00', 15, 16),
    ('dr.rohan.kulkarni@mediqueue.test', 3, '09:00', '13:00', 15, 16),
    ('dr.rohan.kulkarni@mediqueue.test', 4, '09:00', '13:00', 15, 16),
    ('dr.rohan.kulkarni@mediqueue.test', 5, '09:00', '13:00', 15, 16),
    ('dr.rohan.kulkarni@mediqueue.test', 6, '09:00', '13:00', 15, 16)
) AS v(email, day_of_week, start_time, end_time, slot_duration_minutes, max_tokens)
JOIN users u ON u.email = v.email
JOIN doctors dr ON dr.user_id = u.id
ON CONFLICT (doctor_id, day_of_week, start_time) DO NOTHING;

-- ---- Sample appointments (Phase 4) ----
-- Relative to the current week so the demo always has one completed visit and one
-- upcoming booked slot: Asha Rao with Dr. Vikram Mehta (Mondays 09:00 - 13:00).
-- Re-running the script keeps the rows unchanged (matched by patient + reason).

WITH bounds AS (
    SELECT (CURRENT_DATE - (EXTRACT(ISODOW FROM CURRENT_DATE)::int - 1) - 7)::date AS last_monday,
           (CURRENT_DATE - (EXTRACT(ISODOW FROM CURRENT_DATE)::int - 1) + 7)::date AS next_monday
)
INSERT INTO appointments (patient_id, doctor_id, schedule_id, appointment_date, start_time, end_time, status, reason)
SELECT p.id, dr.id, s.id, v.appointment_date, v.start_time, v.end_time, v.status, v.reason
FROM (
    SELECT last_monday AS appointment_date, TIME '09:00' AS start_time, TIME '09:20' AS end_time,
           'COMPLETED' AS status, 'Routine cardiac follow-up' AS reason
    FROM bounds
    UNION ALL
    SELECT next_monday, TIME '09:00', TIME '09:20',
           'BOOKED', 'Cardiology consultation'
    FROM bounds
) AS v
JOIN users pu ON pu.email = 'asha.rao@example.com'
JOIN patients p ON p.user_id = pu.id
JOIN users du ON du.email = 'dr.vikram.mehta@mediqueue.test'
JOIN doctors dr ON dr.user_id = du.id
JOIN doctor_schedules s ON s.doctor_id = dr.id AND s.day_of_week = 1 AND s.start_time = TIME '09:00'
WHERE NOT EXISTS (
    SELECT 1 FROM appointments a
    WHERE a.patient_id = p.id AND a.reason = v.reason
);

-- ---- Sample digital tokens (Phase 5) ----
-- QR payloads are never stored: they are derived from the token id with the server's QR signing
-- key. Re-running keeps one completed token (with a check-in record) and one upcoming waiting token.

WITH bounds AS (
    SELECT (CURRENT_DATE - (EXTRACT(ISODOW FROM CURRENT_DATE)::int - 1) - 7)::date AS last_monday,
           (CURRENT_DATE - (EXTRACT(ISODOW FROM CURRENT_DATE)::int - 1) + 7)::date AS next_monday
)
INSERT INTO queue_tokens (sequence_number, token_number, token_date, source, appointment_id,
                          patient_id, doctor_id, status, checked_in_at, closed_at, close_reason,
                          created_at, updated_at)
SELECT 1, 'T-001', v.token_date, 'APPOINTMENT', a.id, a.patient_id, a.doctor_id, v.status,
       CASE WHEN v.status = 'COMPLETED'
            THEN ((v.token_date + TIME '08:45')::timestamp AT TIME ZONE 'Asia/Kolkata') END,
       CASE WHEN v.status = 'COMPLETED'
            THEN ((v.token_date + TIME '09:20')::timestamp AT TIME ZONE 'Asia/Kolkata') END,
       CASE WHEN v.status = 'COMPLETED' THEN 'Appointment completed' END,
       now(), now()
FROM (
    SELECT last_monday AS token_date, 'COMPLETED' AS status, 'Routine cardiac follow-up' AS reason FROM bounds
    UNION ALL
    SELECT next_monday, 'WAITING', 'Cardiology consultation' FROM bounds
) AS v
JOIN users pu ON pu.email = 'asha.rao@example.com'
JOIN patients p ON p.user_id = pu.id
JOIN users du ON du.email = 'dr.vikram.mehta@mediqueue.test'
JOIN doctors dr ON dr.user_id = du.id
JOIN appointments a ON a.patient_id = p.id AND a.doctor_id = dr.id
                   AND a.appointment_date = v.token_date AND a.reason = v.reason
WHERE NOT EXISTS (
    SELECT 1 FROM queue_tokens t WHERE t.appointment_id = a.id AND t.status <> 'CANCELLED'
);

-- Check-in record for the completed sample token.
INSERT INTO check_ins (token_id, appointment_id, patient_id, doctor_id, method, checked_in_by,
                       checked_in_at, created_at)
SELECT t.id, t.appointment_id, t.patient_id, t.doctor_id, 'RECEPTION_QR', ru.id, t.checked_in_at, now()
FROM queue_tokens t
JOIN appointments a ON a.id = t.appointment_id
JOIN users ru ON ru.email = 'ravi.reception@mediqueue.test'
WHERE t.status = 'COMPLETED'
  AND a.reason = 'Routine cardiac follow-up'
  AND t.checked_in_at IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM check_ins c WHERE c.token_id = t.id);

-- ---- Sample service queues (Phase 8) ----
-- One laboratory queue and one pharmacy queue per branch, matched by hospital code,
-- branch code and queue code so re-running the script keeps the rows unchanged.
-- avg_service_minutes drives the patient wait estimate for the service token.

INSERT INTO service_queues (branch_id, service_type, name, code, description, avg_service_minutes, enabled)
SELECT b.id, v.service_type, v.name, v.code, v.description, v.avg_service_minutes, TRUE
FROM branches b
JOIN hospitals h ON h.id = b.hospital_id
JOIN (VALUES
    ('SUNRISE', 'KOTHRUD', 'LABORATORY', 'Central Laboratory - Sample Collection', 'LAB-1',
     'Blood sample collection, routine pathology and ECG orders raised by doctors at this branch.', 8),
    ('SUNRISE', 'KOTHRUD', 'PHARMACY', 'Main Pharmacy Counter', 'PHARM-1',
     'Outpatient prescription dispensing and medication pickup for doctors at this branch.', 6),
    ('SUNRISE', 'HINJEWADI', 'LABORATORY', 'Hinjewadi Laboratory - Sample Collection', 'LAB-1',
     'Sample collection counter for Hinjewadi outpatient clinics.', 8),
    ('SUNRISE', 'HINJEWADI', 'PHARMACY', 'Hinjewadi Pharmacy Counter', 'PHARM-1',
     'Prescription dispensing counter for Hinjewadi outpatient clinics.', 6),
    ('RIVERSIDE', 'MAIN', 'LABORATORY', 'Riverside Laboratory - Sample Collection', 'LAB-1',
     'Sample collection counter for Riverside outpatient clinics.', 8),
    ('RIVERSIDE', 'MAIN', 'PHARMACY', 'Riverside Pharmacy Counter', 'PHARM-1',
     'Prescription dispensing counter for Riverside outpatient clinics.', 6)
) AS v(hospital_code, branch_code, service_type, name, code, description, avg_service_minutes)
  ON v.hospital_code = h.code AND v.branch_code = b.code
ON CONFLICT (branch_id, code) DO NOTHING;
