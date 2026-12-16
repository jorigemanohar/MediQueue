package com.mediqueue.mediqueue.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mediqueue.mediqueue.entity.Branch;

public interface BranchRepository extends JpaRepository<Branch, Long> {

    List<Branch> findAllByOrderByNameAsc();

    List<Branch> findByHospitalIdOrderByNameAsc(Long hospitalId);

    List<Branch> findByHospitalIdAndEnabledTrueOrderByNameAsc(Long hospitalId);

    boolean existsByHospitalIdAndCodeIgnoreCase(Long hospitalId, String code);

    long countByHospitalId(Long hospitalId);
}
