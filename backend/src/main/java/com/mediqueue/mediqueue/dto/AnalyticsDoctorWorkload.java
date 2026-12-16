package com.mediqueue.mediqueue.dto;

public record AnalyticsDoctorWorkload(
        Long doctorId,
        String doctorName,
        String specialization,
        String departmentName,
        String branchName,
        long appointmentsInRange,
        long completed,
        long noShow,
        long tokensInRange,
        long tokensToday,
        long activeInQueueToday,
        double averageConsultationMinutes) {
}
