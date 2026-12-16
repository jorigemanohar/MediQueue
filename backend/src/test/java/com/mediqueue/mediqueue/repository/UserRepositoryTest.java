package com.mediqueue.mediqueue.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.User;

@DataJpaTest
@ActiveProfiles("test")
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    private User newUser(String email, String fullName, Role role) {
        User user = new User();
        user.setEmail(email);
        user.setFullName(fullName);
        user.setRole(role);
        user.setEnabled(true);
        user.setPasswordHash("$2a$10$abcdefghijklmnopqrstuv");
        return user;
    }

    @Test
    void findsAndChecksUsersByEmailIgnoringCase() {
        userRepository.saveAndFlush(newUser("asha.rao@example.com", "Asha Rao", Role.PATIENT));

        assertThat(userRepository.findByEmailIgnoreCase("ASHA.RAO@EXAMPLE.COM"))
                .isPresent()
                .get()
                .extracting(User::getFullName)
                .isEqualTo("Asha Rao");
        assertThat(userRepository.existsByEmailIgnoreCase("Asha.Rao@Example.com")).isTrue();
        assertThat(userRepository.existsByEmailIgnoreCase("nobody@example.com")).isFalse();
    }

    @Test
    void duplicateEmailIsRejectedByUniqueConstraint() {
        userRepository.saveAndFlush(newUser("dup@example.com", "First User", Role.PATIENT));

        assertThatThrownBy(() -> userRepository.saveAndFlush(newUser("dup@example.com", "Second User", Role.DOCTOR)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void searchFiltersByRoleAndQuery() {
        userRepository.saveAndFlush(newUser("asha.rao@example.com", "Asha Rao", Role.PATIENT));
        userRepository.saveAndFlush(newUser("dr.mehta@hospital.test", "Dr. Mehta", Role.DOCTOR));
        userRepository.saveAndFlush(newUser("dr.khan@hospital.test", "Dr. Khan", Role.DOCTOR));

        PageRequest firstPage = PageRequest.of(0, 10);

        assertThat(userRepository.findAll(UserSpecifications.matches(Role.DOCTOR, null), firstPage).getTotalElements()).isEqualTo(2);
        assertThat(userRepository.findAll(UserSpecifications.matches(null, "asha"), firstPage).getTotalElements()).isEqualTo(1);
        assertThat(userRepository.findAll(UserSpecifications.matches(Role.DOCTOR, "khan"), firstPage).getContent())
                .extracting(User::getEmail)
                .containsExactly("dr.khan@hospital.test");
        assertThat(userRepository.findAll(UserSpecifications.matches(Role.PATIENT, "khan"), firstPage).getTotalElements()).isZero();
        assertThat(userRepository.findAll(UserSpecifications.matches(null, null), firstPage).getTotalElements()).isEqualTo(3);
        assertThat(userRepository.countByRoleAndEnabledTrue(Role.DOCTOR)).isEqualTo(2);
    }
}
