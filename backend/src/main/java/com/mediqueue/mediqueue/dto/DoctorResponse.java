package com.mediqueue.mediqueue.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.User;

public record DoctorResponse(
        Long id,
        Long userId,
        String email,
        String fullName,
        String phone,
        boolean accountEnabled,
        Long departmentId,
        String departmentName,
        Long branchId,
        String branchName,
        Long hospitalId,
        String hospitalName,
        String specialization,
        String qualification,
        String registrationNumber,
        int experienceYears,
        BigDecimal consultationFee,
        int consultationDurationMinutes,
        String bio,
        boolean enabled,
        long scheduleCount,
        Instant createdAt,
        Instant updatedAt) {

    public static DoctorResponse from(Doctor doctor, long scheduleCount) {
        User user = doctor.getUser();
        Department department = doctor.getDepartment();
        return new DoctorResponse(
                doctor.getId(),
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getPhone(),
                user.isEnabled(),
                department.getId(),
                department.getName(),
                department.getBranch().getId(),
                department.getBranch().getName(),
                department.getBranch().getHospital().getId(),
                department.getBranch().getHospital().getName(),
                doctor.getSpecialization(),
                doctor.getQualification(),
                doctor.getRegistrationNumber(),
                doctor.getExperienceYears(),
                doctor.getConsultationFee(),
                doctor.getConsultationDurationMinutes(),
                doctor.getBio(),
                doctor.isEnabled(),
                scheduleCount,
                doctor.getCreatedAt(),
                doctor.getUpdatedAt());
    }
}
