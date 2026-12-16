package com.mediqueue.mediqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.mediqueue.mediqueue.dto.QueueSnapshot;

class QueueBroadcastServiceTest {

    private final SimpMessagingTemplate messagingTemplate = mock(SimpMessagingTemplate.class);
    private final StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private QueueSnapshot snapshot() {
        return new QueueSnapshot(
                QueueSnapshot.EVENT_TYPE,
                4L,
                "Dr. Vikram Mehta",
                "Cardiology",
                "Cardiology",
                "Kothrud Branch",
                "Sunrise Hospital",
                LocalDate.of(2026, 12, 15),
                Instant.parse("2026-12-15T04:30:00Z"),
                null,
                null,
                List.of(),
                new QueueSnapshot.Counts(0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
                null);
    }

    @AfterEach
    void clearSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void topicAndLatestKeyUseDoctorAndDate() {
        assertThat(QueueBroadcastService.topicFor(4L, LocalDate.of(2026, 12, 15)))
                .isEqualTo("/topic/queue/4/2026-12-15");
        assertThat(QueueBroadcastService.latestKey(4L, LocalDate.of(2026, 12, 15)))
                .isEqualTo("mediqueue:queue:latest:4:2026-12-15");
    }

    @Test
    void publishDeliversLocallyWhenRedisDisabled() {
        QueueBroadcastService service = new QueueBroadcastService(messagingTemplate, redisTemplate,
                objectMapper, false);
        QueueSnapshot snapshot = snapshot();

        service.publish(snapshot);

        verify(messagingTemplate).convertAndSend("/topic/queue/4/2026-12-15", snapshot);
        verifyNoInteractions(redisTemplate);
        assertThat(service.isRedisBroadcastEnabled()).isFalse();
    }

    @Test
    @SuppressWarnings("unchecked")
    void publishCachesLatestSnapshotAndFansOutThroughRedisWhenEnabled() throws Exception {
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        QueueBroadcastService service = new QueueBroadcastService(messagingTemplate, redisTemplate,
                objectMapper, true);
        QueueSnapshot snapshot = snapshot();

        service.publish(snapshot);

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOps).set(eq("mediqueue:queue:latest:4:2026-12-15"), jsonCaptor.capture(),
                eq(Duration.ofMinutes(15)));
        verify(redisTemplate).convertAndSend(QueueBroadcastService.REDIS_CHANNEL, jsonCaptor.getValue());
        verify(messagingTemplate, never()).convertAndSend(anyString(), any(Object.class));

        // The Redis subscriber relays the same JSON back to local STOMP clients.
        QueueSnapshot relayed = objectMapper.readValue(jsonCaptor.getValue(), QueueSnapshot.class);
        assertThat(relayed.doctorId()).isEqualTo(4L);
        assertThat(relayed.doctorName()).isEqualTo("Dr. Vikram Mehta");
        assertThat(relayed.tokenDate()).isEqualTo(LocalDate.of(2026, 12, 15));
        assertThat(relayed.type()).isEqualTo("QUEUE_UPDATED");
    }

    @Test
    void publishFallsBackToLocalDeliveryWhenRedisFails() {
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        doThrow(new RuntimeException("Redis down")).when(redisTemplate).convertAndSend(anyString(), anyString());
        QueueBroadcastService service = new QueueBroadcastService(messagingTemplate, redisTemplate,
                objectMapper, true);
        QueueSnapshot snapshot = snapshot();

        service.publish(snapshot);

        verify(messagingTemplate).convertAndSend("/topic/queue/4/2026-12-15", snapshot);
    }

    @Test
    void publishAfterCommitDefersDeliveryUntilTransactionCommits() {
        QueueBroadcastService service = new QueueBroadcastService(messagingTemplate, redisTemplate,
                objectMapper, false);
        QueueSnapshot snapshot = snapshot();
        TransactionSynchronizationManager.initSynchronization();

        service.publishAfterCommit(snapshot);

        verifyNoInteractions(messagingTemplate);

        List<TransactionSynchronization> synchronizations = TransactionSynchronizationManager.getSynchronizations();
        assertThat(synchronizations).hasSize(1);
        synchronizations.forEach(TransactionSynchronization::afterCommit);

        verify(messagingTemplate).convertAndSend("/topic/queue/4/2026-12-15", snapshot);
    }

    @Test
    void publishAfterCommitSendsImmediatelyWithoutTransaction() {
        QueueBroadcastService service = new QueueBroadcastService(messagingTemplate, redisTemplate,
                objectMapper, false);
        QueueSnapshot snapshot = snapshot();

        service.publishAfterCommit(snapshot);

        verify(messagingTemplate).convertAndSend("/topic/queue/4/2026-12-15", snapshot);
    }
}
