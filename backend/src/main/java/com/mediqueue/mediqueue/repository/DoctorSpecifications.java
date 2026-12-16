package com.mediqueue.mediqueue.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import com.mediqueue.mediqueue.entity.Doctor;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;

public final class DoctorSpecifications {

    private DoctorSpecifications() {
    }

    public static Specification<Doctor> matches(Long departmentId, String query) {
        return (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (departmentId != null) {
                predicates.add(cb.equal(root.get("department").get("id"), departmentId));
            }
            if (query != null && !query.isBlank()) {
                String pattern = "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
                Join<Doctor, com.mediqueue.mediqueue.entity.User> user = root.join("user");
                predicates.add(cb.or(
                        cb.like(cb.lower(user.get("fullName")), pattern),
                        cb.like(cb.lower(user.get("email")), pattern),
                        cb.like(cb.lower(root.get("specialization")), pattern)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
