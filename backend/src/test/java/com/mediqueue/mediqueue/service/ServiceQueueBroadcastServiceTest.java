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
import com.mediqueue.mediqueue.dto.ServiceQueueSnapshot;
import com.mediqueue.mediqueue.entity.ServiceType;

class ServiceQueueBroadcastServiceTest {

    private final SimpMessagingTemplate messagingTemplate = mock(SimpMessagingTemplate.class);
    private final StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private ServiceQueueSnapshot snapshot() {
        return new ServiceQueueSnapshot(
                ServiceQueueSnapshot.EVENT_TYPE,
                12L,
                "Central Laboratory - Sample Collection",
                "LAB-1",
                ServiceType.LABORATORY,
                "Kothrud Branch",
                "Sunrise Hospital",
                LocalDate.of(2026, 12, 15),
                Instant.parse("2026-12-15T04:30:00Z"),
                null,
                null,
                List.of(),
                new ServiceQueueSnapshot.Counts(0, 0, 0, 0, 0, 0, 0));
    }

    @AfterEach
    void clearSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void topicAndLatestKeyUseQueueAndDate() {
        assertThat(ServiceQueueBroadcastService.topicFor(12L, LocalDate.of(2026, 12, 15)))
                .isEqualTo("/topic/service-queue/12/2026-12-15");
        assertThat(ServiceQueueBroadcastService.latestKey(12L, LocalDate.of(2026, 12, 15)))
                .isEqualTo("mediqueue:service-queue:latest:12:2026-12-15");
    }

    @Test
    void publishDeliversLocallyWhenRedisDisabled() {
        ServiceQueueBroadcastService service = new ServiceQueueBroadcastService(messagingTemplate, redisTemplate,
                objectMapper, false);
        ServiceQueueSnapshot snapshot = snapshot();

        service.publish(snapshot);

        verify(messagingTemplate).convertAndSend("/topic/service-queue/12/2026-12-15", snapshot);
        verifyNoInteractions(redisTemplate);
        assertThat(service.isRedisBroadcastEnabled()).isFalse();
    }

    @Test
    @SuppressWarnings("unchecked")
    void publishCachesLatestSnapshotAndFansOutThroughRedisWhenEnabled() throws Exception {
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        ServiceQueueBroadcastService service = new ServiceQueueBroadcastService(messagingTemplate, redisTemplate,
                objectMapper, true);
        ServiceQueueSnapshot snapshot = snapshot();

        service.publish(snapshot);

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOps).set(eq("mediqueue:service-queue:latest:12:2026-12-15"), jsonCaptor.capture(),
                eq(Duration.ofMinutes(15)));
        verify(redisTemplate).convertAndSend(ServiceQueueBroadcastService.REDIS_CHANNEL, jsonCaptor.getValue());
        verify(messagingTemplate, never()).convertAndSend(anyString(), any(Object.class));

        ServiceQueueSnapshot relayed = objectMapper.readValue(jsonCaptor.getValue(), ServiceQueueSnapshot.class);
        assertThat(relayed.queueId()).isEqualTo(12L);
        assertThat(relayed.queueName()).isEqualTo("Central Laboratory - Sample Collection");
        assertThat(relayed.serviceType()).isEqualTo(ServiceType.LABORATORY);
        assertThat(relayed.tokenDate()).isEqualTo(LocalDate.of(2026, 12, 15));
        assertThat(relayed.type()).isEqualTo("SERVICE_QUEUE_UPDATED");
    }

    @Test
    void publishFallsBackToLocalDeliveryWhenRedisFails() {
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        doThrow(new RuntimeException("Redis down")).when(redisTemplate).convertAndSend(anyString(), anyString());
        ServiceQueueBroadcastService service = new ServiceQueueBroadcastService(messagingTemplate, redisTemplate,
                objectMapper, true);
        ServiceQueueSnapshot snapshot = snapshot();

        service.publish(snapshot);

        verify(messagingTemplate).convertAndSend("/topic/service-queue/12/2026-12-15", snapshot);
    }

    @Test
    void publishAfterCommitDefersDeliveryUntilTransactionCommits() {
        ServiceQueueBroadcastService service = new ServiceQueueBroadcastService(messagingTemplate, redisTemplate,
                objectMapper, false);
        ServiceQueueSnapshot snapshot = snapshot();
        TransactionSynchronizationManager.initSynchronization();

        service.publishAfterCommit(snapshot);

        verifyNoInteractions(messagingTemplate);

        List<TransactionSynchronization> synchronizations = TransactionSynchronizationManager.getSynchronizations();
        assertThat(synchronizations).hasSize(1);
        synchronizations.forEach(TransactionSynchronization::afterCommit);

        verify(messagingTemplate).convertAndSend("/topic/service-queue/12/2026-12-15", snapshot);
    }

    @Test
    void publishAfterCommitSendsImmediatelyWithoutTransaction() {
        ServiceQueueBroadcastService service = new ServiceQueueBroadcastService(messagingTemplate, redisTemplate,
                objectMapper, false);
        ServiceQueueSnapshot snapshot = snapshot();

        service.publishAfterCommit(snapshot);

        verify(messagingTemplate).convertAndSend("/topic/service-queue/12/2026-12-15", snapshot);
    }
}
