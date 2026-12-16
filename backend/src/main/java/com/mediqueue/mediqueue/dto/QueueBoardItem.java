package com.mediqueue.mediqueue.dto;

import java.time.Instant;

import com.mediqueue.mediqueue.entity.QueueToken;

/**
 * Privacy-safe queue entry used in live broadcasts, patient tracking and the public display.
 * Deliberately carries no patient name, phone or id.
 */
public record QueueBoardItem(
        String tokenNumber,
        int sequenceNumber,
        boolean called,
        Instant calledAt,
        int callCount) {

    public static QueueBoardItem from(QueueToken token) {
        boolean called = token.getStatus() == com.mediqueue.mediqueue.entity.TokenStatus.CHECKED_IN
                && token.getCalledAt() != null;
        return new QueueBoardItem(token.getTokenNumber(), token.getSequenceNumber(),
                called, token.getCalledAt(), token.getCallCount());
    }
}
