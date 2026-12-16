package com.mediqueue.mediqueue.service;

import java.time.Duration;
import java.time.LocalDate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mediqueue.mediqueue.dto.ServiceQueueSnapshot;

/**
 * Fans privacy-safe laboratory/pharmacy service queue snapshots out to WebSocket subscribers.
 * Mirrors {@link QueueBroadcastService}: publishes through Redis when enabled so every backend
 * instance relays the snapshot, caches the latest snapshot for fallbacks, and degrades to local
 * STOMP delivery when Redis is unavailable.
 */
@Service
public class ServiceQueueBroadcastService {

    public static final String REDIS_CHANNEL = "mediqueue:service-queue:updates";
    public static final String LATEST_KEY_PREFIX = "mediqueue:service-queue:latest:";

    private static final Logger log = LoggerFactory.getLogger(ServiceQueueBroadcastService.class);
    private static final Duration LATEST_TTL = Duration.ofMinutes(15);

    private final SimpMessagingTemplate messagingTemplate;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final boolean redisBroadcastEnabled;

    public ServiceQueueBroadcastService(SimpMessagingTemplate messagingTemplate,
                                        StringRedisTemplate redisTemplate,
                                        ObjectMapper objectMapper,
                                        @Value("${app.queue.redis-broadcast-enabled:true}") boolean redisBroadcastEnabled) {
        this.messagingTemplate = messagingTemplate;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.redisBroadcastEnabled = redisBroadcastEnabled;
    }

    public static String topicFor(Long queueId, LocalDate tokenDate) {
        return "/topic/service-queue/" + queueId + "/" + tokenDate;
    }

    public static String latestKey(Long queueId, LocalDate tokenDate) {
        return LATEST_KEY_PREFIX + queueId + ":" + tokenDate;
    }

    public boolean isRedisBroadcastEnabled() {
        return redisBroadcastEnabled;
    }

    public void publishAfterCommit(ServiceQueueSnapshot snapshot) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publish(snapshot);
                }
            });
        } else {
            publish(snapshot);
        }
    }

    public void publish(ServiceQueueSnapshot snapshot) {
        if (!redisBroadcastEnabled) {
            deliverLocally(snapshot);
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(snapshot);
            redisTemplate.opsForValue().set(latestKey(snapshot.queueId(), snapshot.tokenDate()), json, LATEST_TTL);
            redisTemplate.convertAndSend(REDIS_CHANNEL, json);
        } catch (Exception ex) {
            log.warn("Redis service queue broadcast failed ({}); delivering locally instead.", ex.getMessage());
            deliverLocally(snapshot);
        }
    }

    public void deliverLocally(ServiceQueueSnapshot snapshot) {
        messagingTemplate.convertAndSend(topicFor(snapshot.queueId(), snapshot.tokenDate()), snapshot);
    }
}
