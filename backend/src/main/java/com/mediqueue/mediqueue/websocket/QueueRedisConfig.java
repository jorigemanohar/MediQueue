package com.mediqueue.mediqueue.websocket;

import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mediqueue.mediqueue.dto.QueueSnapshot;
import com.mediqueue.mediqueue.dto.ServiceQueueSnapshot;
import com.mediqueue.mediqueue.service.QueueBroadcastService;
import com.mediqueue.mediqueue.service.ServiceQueueBroadcastService;

/**
 * Relays queue snapshots published on the Redis fan-out channels to this instance's STOMP
 * clients. Disabled in tests via app.queue.redis-broadcast-enabled=false.
 */
@Configuration
@ConditionalOnProperty(name = "app.queue.redis-broadcast-enabled", havingValue = "true", matchIfMissing = true)
public class QueueRedisConfig {

    private static final Logger log = LoggerFactory.getLogger(QueueRedisConfig.class);

    @Bean
    public RedisMessageListenerContainer queueRedisListenerContainer(RedisConnectionFactory connectionFactory,
                                                                     QueueBroadcastService broadcastService,
                                                                     ServiceQueueBroadcastService serviceBroadcastService,
                                                                     ObjectMapper objectMapper) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener((message, pattern) -> {
            try {
                String json = new String(message.getBody(), StandardCharsets.UTF_8);
                broadcastService.deliverLocally(objectMapper.readValue(json, QueueSnapshot.class));
            } catch (Exception ex) {
                log.warn("Failed to relay queue update from Redis: {}", ex.getMessage());
            }
        }, new ChannelTopic(QueueBroadcastService.REDIS_CHANNEL));
        container.addMessageListener((message, pattern) -> {
            try {
                String json = new String(message.getBody(), StandardCharsets.UTF_8);
                serviceBroadcastService.deliverLocally(objectMapper.readValue(json, ServiceQueueSnapshot.class));
            } catch (Exception ex) {
                log.warn("Failed to relay service queue update from Redis: {}", ex.getMessage());
            }
        }, new ChannelTopic(ServiceQueueBroadcastService.REDIS_CHANNEL));
        return container;
    }
}
