package com.mediqueue.mediqueue.dto;

import java.util.List;

/**
 * Data a doctor needs to raise service orders: the laboratory and pharmacy queues at the doctor's
 * own branch (null when that branch has no enabled queue of that type) and the doctor's patients.
 */
public record ServiceOrderContextResponse(
        String doctorName,
        String departmentName,
        String branchName,
        String hospitalName,
        ServiceQueueOptionResponse laboratoryQueue,
        ServiceQueueOptionResponse pharmacyQueue,
        List<ServiceOrderPatientOption> patients) {
}
