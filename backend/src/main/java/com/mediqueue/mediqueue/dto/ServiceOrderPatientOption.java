package com.mediqueue.mediqueue.dto;

import java.time.LocalDate;

/** A patient the doctor has seen (or will see) who can receive a laboratory or pharmacy order. */
public record ServiceOrderPatientOption(
        Long patientId,
        String patientName,
        String phone,
        LocalDate lastAppointmentDate,
        String lastAppointmentStatus) {
}
