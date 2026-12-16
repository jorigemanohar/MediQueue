package com.mediqueue.mediqueue.dto;

public record AnalyticsDepartmentCount(
        Long departmentId,
        String departmentName,
        Long branchId,
        String branchName,
        String hospitalName,
        long appointmentCount,
        long distinctPatients,
        long completedCount) {
}
