package com.mediqueue.mediqueue.dto;

import java.time.Instant;
import java.time.LocalDate;

import com.mediqueue.mediqueue.entity.TokenStatus;

public record KioskCheckInResponse(
        String tokenNumber,
        String doctorName,
        String departmentName,
        String branchName,
        String hospitalName,
        LocalDate tokenDate,
        TokenStatus status,
        Instant checkedInAt,
        String message) {
}
