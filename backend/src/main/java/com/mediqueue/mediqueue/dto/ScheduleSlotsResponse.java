package com.mediqueue.mediqueue.dto;

import java.time.LocalTime;
import java.util.List;

public record ScheduleSlotsResponse(
        Long scheduleId,
        LocalTime windowStart,
        LocalTime windowEnd,
        int slotDurationMinutes,
        int maxTokens,
        int slotsPerDay,
        int capacity,
        int bookedCount,
        int availableCount,
        List<SlotOptionResponse> slots) {
}
