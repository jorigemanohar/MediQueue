package com.mediqueue.mediqueue.dto;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.Locale;

import com.mediqueue.mediqueue.entity.DoctorSchedule;

public record ScheduleResponse(
        Long id,
        Long doctorId,
        int dayOfWeek,
        String dayName,
        LocalTime startTime,
        LocalTime endTime,
        int slotDurationMinutes,
        int maxTokens,
        int slotsPerDay,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt) {

    public static ScheduleResponse from(DoctorSchedule schedule) {
        return new ScheduleResponse(
                schedule.getId(),
                schedule.getDoctor().getId(),
                schedule.getDayOfWeek(),
                dayName(schedule.getDayOfWeek()),
                schedule.getStartTime(),
                schedule.getEndTime(),
                schedule.getSlotDurationMinutes(),
                schedule.getMaxTokens(),
                slotsPerDay(schedule),
                schedule.isEnabled(),
                schedule.getCreatedAt(),
                schedule.getUpdatedAt());
    }

    public static String dayName(int dayOfWeek) {
        DayOfWeek day = DayOfWeek.of(dayOfWeek);
        return day.getDisplayName(TextStyle.FULL, Locale.ENGLISH);
    }

    public static int slotsPerDay(DoctorSchedule schedule) {
        long totalMinutes = Duration.between(schedule.getStartTime(), schedule.getEndTime()).toMinutes();
        return schedule.getSlotDurationMinutes() <= 0 ? 0 : (int) (totalMinutes / schedule.getSlotDurationMinutes());
    }
}
