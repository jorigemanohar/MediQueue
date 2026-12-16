package com.mediqueue.mediqueue.service;

import java.time.Duration;
import java.time.LocalDate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mediqueue.mediqueue.dto.QueueSnapshot;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Fans live queue snapshots out to WebSocket subscribers. When Redis is enabled (the default)
 * the snapshot is published on a Redis channel so every backend instance relays it to its own
 * STOMP clients, and the latest snapshot is cached for display fallbacks. If Redis is
 * unreachable the broadcast falls back to local delivery so the live queue never goes dark.
 */
@Service
public class QueueBroadcastService {

    public static final String REDIS_CHANNEL = "mediqueue:queue:updates";
    public static final String LATEST_KEY_PREFIX = "mediqueue:queue:latest:";

    private static final Logger log = LoggerFactory.getLogger(QueueBroadcastService.class);
    private static final Duration LATEST_TTL = Duration.ofMinutes(15);

    private final SimpMessagingTemplate messagingTemplate;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final boolean redisBroadcastEnabled;

    public QueueBroadcastService(SimpMessagingTemplate messagingTemplate,
                                 StringRedisTemplate redisTemplate,
                                 ObjectMapper objectMapper,
                                 @Value("${app.queue.redis-broadcast-enabled:true}") boolean redisBroadcastEnabled) {
        this.messagingTemplate = messagingTemplate;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.redisBroadcastEnabled = redisBroadcastEnabled;
    }

    public static String topicFor(Long doctorId, LocalDate tokenDate) {
        return "/topic/queue/" + doctorId + "/" + tokenDate;
    }

    public static String latestKey(Long doctorId, LocalDate tokenDate) {
        return LATEST_KEY_PREFIX + doctorId + ":" + tokenDate;
    }

    public boolean isRedisBroadcastEnabled() {
        return redisBroadcastEnabled;
    }

    public void publishAfterCommit(QueueSnapshot snapshot) {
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

    public void publish(QueueSnapshot snapshot) {
        if (!redisBroadcastEnabled) {
            deliverLocally(snapshot);
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(snapshot);
            redisTemplate.opsForValue().set(latestKey(snapshot.doctorId(), snapshot.tokenDate()), json, LATEST_TTL);
            redisTemplate.convertAndSend(REDIS_CHANNEL, json);
        } catch (Exception ex) {
            log.warn("Redis queue broadcast failed ({}); delivering locally instead.", ex.getMessage());
            deliverLocally(snapshot);
        }
    }

    public void deliverLocally(QueueSnapshot snapshot) {
        messagingTemplate.convertAndSend(topicFor(snapshot.doctorId(), snapshot.tokenDate()), snapshot);
    }
}
