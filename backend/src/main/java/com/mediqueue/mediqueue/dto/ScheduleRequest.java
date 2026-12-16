package com.mediqueue.mediqueue.dto;

import java.time.LocalTime;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ScheduleRequest(
        @NotNull(message = "Day of week is required")
        @Min(value = 1, message = "Day of week must be between 1 (Monday) and 7 (Sunday)")
        @Max(value = 7, message = "Day of week must be between 1 (Monday) and 7 (Sunday)")
        Integer dayOfWeek,

        @NotNull(message = "Start time is required")
        LocalTime startTime,

        @NotNull(message = "End time is required")
        LocalTime endTime,

        @NotNull(message = "Slot duration is required")
        @Min(value = 5, message = "Slot duration must be at least 5 minutes")
        @Max(value = 120, message = "Slot duration must be at most 120 minutes")
        Integer slotDurationMinutes,

        @NotNull(message = "Maximum tokens is required")
        @Min(value = 1, message = "Maximum tokens must be at least 1")
        @Max(value = 200, message = "Maximum tokens must be at most 200")
        Integer maxTokens,

        Boolean enabled) {
}
