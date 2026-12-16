package com.mediqueue.mediqueue.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mediqueue.mediqueue.entity.Hospital;

public interface HospitalRepository extends JpaRepository<Hospital, Long> {

    List<Hospital> findAllByOrderByNameAsc();

    List<Hospital> findByEnabledTrueOrderByNameAsc();

    boolean existsByCodeIgnoreCase(String code);
}
