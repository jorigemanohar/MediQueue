package com.mediqueue.mediqueue.dto;

import java.time.Instant;

import com.mediqueue.mediqueue.entity.CheckInMethod;

public record CheckInResponse(
        Long checkInId,
        TokenResponse token,
        CheckInMethod method,
        Instant checkedInAt,
        String checkedInByName,
        String message) {
}
