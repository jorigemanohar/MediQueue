package com.mediqueue.mediqueue.repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.QueueToken;
import com.mediqueue.mediqueue.entity.TokenSource;
import com.mediqueue.mediqueue.entity.TokenStatus;
import com.mediqueue.mediqueue.entity.User;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

public final class QueueTokenSpecifications {

    private static final List<TokenStatus> ACTIVE_STATUSES = List.of(
            TokenStatus.WAITING, TokenStatus.CHECKED_IN, TokenStatus.IN_CONSULTATION);

    private QueueTokenSpecifications() {
    }

    public static Specification<QueueToken> forPatient(Long patientId, String scope, LocalDate today) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("patient").get("id"), patientId));
            if ("upcoming".equals(scope)) {
                predicates.add(upcomingPredicate(root, cb, today));
            } else if ("past".equals(scope)) {
                predicates.add(cb.not(upcomingPredicate(root, cb, today)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    public static Specification<QueueToken> forReception(LocalDate date, Long doctorId, TokenStatus status,
                                                         TokenSource source, String query) {
        return (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (date != null) {
                predicates.add(cb.equal(root.get("tokenDate"), date));
            }
            if (doctorId != null) {
                predicates.add(cb.equal(root.get("doctor").get("id"), doctorId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (source != null) {
                predicates.add(cb.equal(root.get("source"), source));
            }
            if (query != null && !query.isBlank()) {
                String pattern = "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
                Join<QueueToken, Patient> patient = root.join("patient");
                Join<Patient, User> patientUser = patient.join("user");
                Join<QueueToken, Doctor> doctor = root.join("doctor");
                Join<Doctor, User> doctorUser = doctor.join("user");
                predicates.add(cb.or(
                        cb.like(cb.lower(patientUser.get("fullName")), pattern),
                        cb.like(patientUser.get("phone"), pattern),
                        cb.like(cb.lower(patientUser.get("email")), pattern),
                        cb.like(cb.lower(doctorUser.get("fullName")), pattern),
                        cb.like(cb.lower(root.get("tokenNumber")), pattern)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Predicate upcomingPredicate(Root<QueueToken> root, jakarta.persistence.criteria.CriteriaBuilder cb,
                                               LocalDate today) {
        return cb.and(
                cb.greaterThanOrEqualTo(root.get("tokenDate"), today),
                root.get("status").in(ACTIVE_STATUSES));
    }
}
