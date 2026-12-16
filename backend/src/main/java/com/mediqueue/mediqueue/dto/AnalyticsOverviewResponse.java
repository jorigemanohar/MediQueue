package com.mediqueue.mediqueue.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record AnalyticsOverviewResponse(
        LocalDate from,
        LocalDate to,
        LocalDate generatedFor,
        Instant generatedAt,
        long totalRegisteredPatients,
        long newPatientsInRange,
        long dailyAppointments,
        long completedConsultations,
        long pendingAppointments,
        long cancelledAppointments,
        long noShowAppointments,
        double noShowRate,
        long currentQueueSize,
        long doctorQueueActiveToday,
        long serviceQueueActiveToday,
        double averageWaitingTimeMinutes,
        double averageConsultationMinutes,
        double averageServiceWaitMinutes,
        double averageServiceMinutes,
        Integer peakHour,
        List<AnalyticsDailyPoint> dailySeries,
        List<AnalyticsDepartmentCount> departmentWisePatients,
        List<AnalyticsDoctorWorkload> doctorWorkloads,
        List<AnalyticsHourlyCount> peakHours,
        List<AnalyticsBranchReport> branchReports,
        List<AnalyticsServiceQueueVolume> serviceQueueVolumes) {
}
