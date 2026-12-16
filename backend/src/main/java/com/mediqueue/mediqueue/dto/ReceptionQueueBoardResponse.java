package com.mediqueue.mediqueue.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ReceptionQueueBoardResponse(
        LocalDate tokenDate,
        Instant serverTime,
        List<DoctorQueueView> doctors) {
}
