package com.mediqueue.mediqueue.dto;

import java.time.Instant;

import com.mediqueue.mediqueue.entity.ServiceToken;
import com.mediqueue.mediqueue.entity.ServiceTokenStatus;

/**
 * Privacy-safe service queue entry used in live broadcasts and the public display. Deliberately
 * carries no patient name, phone or id.
 */
public record ServiceBoardItem(
        String tokenNumber,
        int sequenceNumber,
        boolean called,
        Instant calledAt,
        int callCount) {

    public static ServiceBoardItem from(ServiceToken token) {
        return new ServiceBoardItem(
                token.getTokenNumber(),
                token.getSequenceNumber(),
                token.getStatus() == ServiceTokenStatus.CALLED,
                token.getCalledAt(),
                token.getCallCount());
    }
}
