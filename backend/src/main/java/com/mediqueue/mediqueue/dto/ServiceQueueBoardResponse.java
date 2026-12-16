package com.mediqueue.mediqueue.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Staff landing payload: every queue of the staff member's service type plus a date. */
public record ServiceQueueBoardResponse(
        LocalDate tokenDate,
        Instant serverTime,
        List<ServiceQueueSummary> queues) {
}
