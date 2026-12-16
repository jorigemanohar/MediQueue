package com.mediqueue.mediqueue.dto;

public record AnalyticsBranchReport(
        Long branchId,
        String branchName,
        Long hospitalId,
        String hospitalName,
        long appointmentsInRange,
        long completed,
        long cancelled,
        long noShow,
        long activeTokensToday,
        long serviceTokensInRange,
        long completedServices,
        double averageWaitingTimeMinutes) {
}
