package com.mediqueue.mediqueue.repository;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.mediqueue.mediqueue.entity.Patient;

public interface PatientRepository extends JpaRepository<Patient, Long>, JpaSpecificationExecutor<Patient> {

    Optional<Patient> findByUserId(Long userId);

    boolean existsByUserId(Long userId);

    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(Instant start, Instant endExclusive);
}
