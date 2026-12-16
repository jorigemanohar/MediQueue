package com.mediqueue.mediqueue.dto;

import java.time.Instant;

import com.mediqueue.mediqueue.entity.Branch;

public record BranchResponse(
        Long id,
        Long hospitalId,
        String hospitalName,
        String name,
        String code,
        String address,
        String city,
        String state,
        String phone,
        String email,
        boolean enabled,
        long departmentCount,
        Instant createdAt,
        Instant updatedAt) {

    public static BranchResponse from(Branch branch, long departmentCount) {
        return new BranchResponse(
                branch.getId(),
                branch.getHospital().getId(),
                branch.getHospital().getName(),
                branch.getName(),
                branch.getCode(),
                branch.getAddress(),
                branch.getCity(),
                branch.getState(),
                branch.getPhone(),
                branch.getEmail(),
                branch.isEnabled(),
                departmentCount,
                branch.getCreatedAt(),
                branch.getUpdatedAt());
    }
}
