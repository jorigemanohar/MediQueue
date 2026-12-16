package com.mediqueue.mediqueue.repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import com.mediqueue.mediqueue.entity.Appointment;
import com.mediqueue.mediqueue.entity.AppointmentStatus;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.User;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

public final class AppointmentSpecifications {

    private AppointmentSpecifications() {
    }

    public static Specification<Appointment> forPatient(Long patientId, String scope, LocalDate today) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("patient").get("id"), patientId));
            addScope(predicates, root, cb, scope, today);
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    public static Specification<Appointment> forDoctor(Long doctorId, LocalDate date, AppointmentStatus status,
                                                       String scope, LocalDate today) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("doctor").get("id"), doctorId));
            if (date != null) {
                predicates.add(cb.equal(root.get("appointmentDate"), date));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            addScope(predicates, root, cb, scope, today);
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    public static Specification<Appointment> forReception(Long patientId, Long doctorId, LocalDate date,
                                                          AppointmentStatus status, String query,
                                                          String scope, LocalDate today) {
        return (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (patientId != null) {
                predicates.add(cb.equal(root.get("patient").get("id"), patientId));
            }
            if (doctorId != null) {
                predicates.add(cb.equal(root.get("doctor").get("id"), doctorId));
            }
            if (date != null) {
                predicates.add(cb.equal(root.get("appointmentDate"), date));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (query != null && !query.isBlank()) {
                String pattern = "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
                Join<Appointment, Patient> patient = root.join("patient");
                Join<Patient, User> patientUser = patient.join("user");
                Join<Appointment, Doctor> doctor = root.join("doctor");
                Join<Doctor, User> doctorUser = doctor.join("user");
                predicates.add(cb.or(
                        cb.like(cb.lower(patientUser.get("fullName")), pattern),
                        cb.like(cb.lower(patientUser.get("email")), pattern),
                        cb.like(patientUser.get("phone"), pattern),
                        cb.like(cb.lower(doctorUser.get("fullName")), pattern)));
            }
            addScope(predicates, root, cb, scope, today);
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static void addScope(List<Predicate> predicates, Root<Appointment> root, jakarta.persistence.criteria.CriteriaBuilder cb,
                                 String scope, LocalDate today) {
        if ("upcoming".equals(scope)) {
            predicates.add(cb.and(
                    cb.equal(root.get("status"), AppointmentStatus.BOOKED),
                    cb.greaterThanOrEqualTo(root.get("appointmentDate"), today)));
        } else if ("past".equals(scope)) {
            predicates.add(cb.or(
                    cb.notEqual(root.get("status"), AppointmentStatus.BOOKED),
                    cb.lessThan(root.get("appointmentDate"), today)));
        }
    }
}
