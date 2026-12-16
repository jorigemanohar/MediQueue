package com.mediqueue.mediqueue.dto;

import java.time.Instant;

import com.mediqueue.mediqueue.entity.CheckIn;
import com.mediqueue.mediqueue.entity.CheckInMethod;
import com.mediqueue.mediqueue.entity.User;

public record CheckInSummary(
        Long id,
        CheckInMethod method,
        Instant checkedInAt,
        String checkedInByName) {

    public static CheckInSummary from(CheckIn checkIn) {
        User user = checkIn.getCheckedInBy();
        return new CheckInSummary(
                checkIn.getId(),
                checkIn.getMethod(),
                checkIn.getCheckedInAt(),
                user == null ? null : user.getFullName());
    }
}
