package com.mediqueue.mediqueue.dto;

import java.time.LocalDate;

public record AnalyticsDailyPoint(
        LocalDate date,
        long total,
        long completed,
        long cancelled,
        long noShow,
        long booked) {
}
