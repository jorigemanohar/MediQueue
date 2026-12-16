package com.mediqueue.mediqueue.dto;

import java.time.Instant;

import com.mediqueue.mediqueue.entity.Hospital;

public record HospitalResponse(
        Long id,
        String name,
        String code,
        String description,
        String address,
        String city,
        String state,
        String phone,
        String email,
        boolean enabled,
        long branchCount,
        Instant createdAt,
        Instant updatedAt) {

    public static HospitalResponse from(Hospital hospital, long branchCount) {
        return new HospitalResponse(
                hospital.getId(),
                hospital.getName(),
                hospital.getCode(),
                hospital.getDescription(),
                hospital.getAddress(),
                hospital.getCity(),
                hospital.getState(),
                hospital.getPhone(),
                hospital.getEmail(),
                hospital.isEnabled(),
                branchCount,
                hospital.getCreatedAt(),
                hospital.getUpdatedAt());
    }
}
