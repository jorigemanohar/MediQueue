package com.mediqueue.mediqueue.dto;

import java.time.LocalTime;

public record SlotOptionResponse(
        LocalTime startTime,
        LocalTime endTime,
        String status) {
}
