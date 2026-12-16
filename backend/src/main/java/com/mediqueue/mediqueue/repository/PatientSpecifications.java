package com.mediqueue.mediqueue.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import com.mediqueue.mediqueue.entity.Patient;
import com.mediqueue.mediqueue.entity.User;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;

public final class PatientSpecifications {

    private PatientSpecifications() {
    }

    public static Specification<Patient> searchable(String query) {
        return (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            Join<Patient, User> user = root.join("user");
            predicates.add(cb.isTrue(user.get("enabled")));
            if (query != null && !query.isBlank()) {
                String trimmed = query.trim();
                String pattern = "%" + trimmed.toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(user.get("fullName")), pattern),
                        cb.like(cb.lower(user.get("email")), pattern),
                        cb.like(user.get("phone"), "%" + trimmed + "%")));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
