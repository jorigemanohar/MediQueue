package com.mediqueue.mediqueue.dto;

import com.mediqueue.mediqueue.entity.Doctor;

/** Public doctor option for the self-service queue display (no personal or contact details). */
public record KioskQueueDoctorResponse(
        Long doctorId,
        String doctorName,
        String specialization,
        String departmentName,
        String branchName,
        String hospitalName) {

    public static KioskQueueDoctorResponse from(Doctor doctor) {
        return new KioskQueueDoctorResponse(
                doctor.getId(),
                doctor.getUser().getFullName(),
                doctor.getSpecialization(),
                doctor.getDepartment().getName(),
                doctor.getDepartment().getBranch().getName(),
                doctor.getDepartment().getBranch().getHospital().getName());
    }
}
