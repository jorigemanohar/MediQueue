package com.mediqueue.mediqueue.dto;

import java.time.Instant;

import com.mediqueue.mediqueue.entity.Department;

public record DepartmentResponse(
        Long id,
        Long branchId,
        String branchName,
        Long hospitalId,
        String hospitalName,
        String name,
        String code,
        String description,
        boolean enabled,
        long doctorCount,
        Instant createdAt,
        Instant updatedAt) {

    public static DepartmentResponse from(Department department, long doctorCount) {
        return new DepartmentResponse(
                department.getId(),
                department.getBranch().getId(),
                department.getBranch().getName(),
                department.getBranch().getHospital().getId(),
                department.getBranch().getHospital().getName(),
                department.getName(),
                department.getCode(),
                department.getDescription(),
                department.isEnabled(),
                doctorCount,
                department.getCreatedAt(),
                department.getUpdatedAt());
    }
}
