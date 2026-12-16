package com.mediqueue.mediqueue.dto;

public record AnalyticsHourlyCount(
        int hour,
        long appointmentCount,
        long checkInCount) {
}
