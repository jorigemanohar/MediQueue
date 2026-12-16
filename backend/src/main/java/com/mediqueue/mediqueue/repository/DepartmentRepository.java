package com.mediqueue.mediqueue.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mediqueue.mediqueue.entity.Department;

public interface DepartmentRepository extends JpaRepository<Department, Long> {

    List<Department> findByBranchIdOrderByNameAsc(Long branchId);

    List<Department> findByBranchIdAndEnabledTrueOrderByNameAsc(Long branchId);

    boolean existsByBranchIdAndCodeIgnoreCase(Long branchId, String code);

    long countByBranchId(Long branchId);
}
