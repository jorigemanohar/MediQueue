package com.mediqueue.mediqueue.dto;

import java.time.LocalDate;
import java.util.List;

public record DoctorSlotsResponse(
        Long doctorId,
        String doctorName,
        String specialization,
        LocalDate date,
        int dayOfWeek,
        String dayName,
        boolean bookable,
        String message,
        List<ScheduleSlotsResponse> schedules) {
}
