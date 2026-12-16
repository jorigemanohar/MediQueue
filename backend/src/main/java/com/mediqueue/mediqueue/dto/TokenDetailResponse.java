package com.mediqueue.mediqueue.dto;

public record TokenDetailResponse(
        TokenResponse token,
        String qrPayload,
        String qrImageDataUrl,
        CheckInSummary checkIn) {
}
