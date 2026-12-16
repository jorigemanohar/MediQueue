package com.mediqueue.mediqueue.dto;

import com.mediqueue.mediqueue.entity.Branch;
import com.mediqueue.mediqueue.entity.ServiceQueue;
import com.mediqueue.mediqueue.entity.ServiceType;

public record ServiceQueueOptionResponse(
        Long queueId,
        String queueName,
        String queueCode,
        ServiceType serviceType,
        Long branchId,
        String branchName,
        String hospitalName,
        int averageServiceMinutes) {

    public static ServiceQueueOptionResponse from(ServiceQueue queue) {
        Branch branch = queue.getBranch();
        return new ServiceQueueOptionResponse(
                queue.getId(),
                queue.getName(),
                queue.getCode(),
                queue.getServiceType(),
                branch.getId(),
                branch.getName(),
                branch.getHospital().getName(),
                queue.getAvgServiceMinutes());
    }
}
