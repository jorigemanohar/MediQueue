package com.mediqueue.mediqueue.dto;

import java.util.List;

public record CatalogDoctorDetailResponse(
        CatalogDoctorResponse doctor,
        List<ScheduleResponse> schedules) {
}
