package com.mediqueue.mediqueue.dto;

import java.math.BigDecimal;

import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.User;

public record CatalogDoctorResponse(
        Long id,
        String fullName,
        String specialization,
        String qualification,
        String registrationNumber,
        int experienceYears,
        BigDecimal consultationFee,
        int consultationDurationMinutes,
        String bio,
        Long departmentId,
        String departmentName,
        Long branchId,
        String branchName,
        Long hospitalId,
        String hospitalName) {

    public static CatalogDoctorResponse from(Doctor doctor) {
        User user = doctor.getUser();
        Department department = doctor.getDepartment();
        return new CatalogDoctorResponse(
                doctor.getId(),
                user.getFullName(),
                doctor.getSpecialization(),
                doctor.getQualification(),
                doctor.getRegistrationNumber(),
                doctor.getExperienceYears(),
                doctor.getConsultationFee(),
                doctor.getConsultationDurationMinutes(),
                doctor.getBio(),
                department.getId(),
                department.getName(),
                department.getBranch().getId(),
                department.getBranch().getName(),
                department.getBranch().getHospital().getId(),
                department.getBranch().getHospital().getName());
    }
}
