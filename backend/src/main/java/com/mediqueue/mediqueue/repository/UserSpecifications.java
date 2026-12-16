package com.mediqueue.mediqueue.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.User;

import jakarta.persistence.criteria.Predicate;

public final class UserSpecifications {

    private UserSpecifications() {
    }

    public static Specification<User> matches(Role role, String query) {
        return (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }
            if (query != null && !query.isBlank()) {
                String pattern = "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("fullName")), pattern),
                        cb.like(cb.lower(root.get("email")), pattern)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
