package com.mediqueue.mediqueue.service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.mediqueue.mediqueue.dto.HealthResponse;
import com.mediqueue.mediqueue.dto.HealthResponse.ServiceStatus;

@Service
public class HealthService {

    private final JdbcTemplate jdbcTemplate;
    private final StringRedisTemplate redisTemplate;
    private final long redisTimeoutMs;

    public HealthService(JdbcTemplate jdbcTemplate,
                         StringRedisTemplate redisTemplate,
                         @Value("${app.health.redis-timeout-ms:1500}") long redisTimeoutMs) {
        this.jdbcTemplate = jdbcTemplate;
        this.redisTemplate = redisTemplate;
        this.redisTimeoutMs = redisTimeoutMs;
    }

    public HealthResponse check() {
        ServiceStatus database = checkDatabase();
        ServiceStatus redis = checkRedis();

        Map<String, ServiceStatus> components = new LinkedHashMap<>();
        components.put("database", database);
        components.put("redis", redis);

        String overall;
        if (!"UP".equals(database.status())) {
            overall = "DOWN";
        } else if (!"UP".equals(redis.status())) {
            overall = "DEGRADED";
        } else {
            overall = "UP";
        }

        return new HealthResponse(overall, "mediqueue", "1.0.0", Instant.now(), components);
    }

    private ServiceStatus checkDatabase() {
        try {
            String version = jdbcTemplate.queryForObject("select current_setting('server_version')", String.class);
            String database = jdbcTemplate.queryForObject("select current_database()", String.class);
            return new ServiceStatus("UP", "PostgreSQL " + version + " / database " + database);
        } catch (Exception ex) {
            return new ServiceStatus("DOWN", rootMessage(ex));
        }
    }

    private ServiceStatus checkRedis() {
        try {
            String pong = redisTemplate.execute((RedisCallback<String>) RedisConnection::ping);
            if ("PONG".equalsIgnoreCase(pong)) {
                return new ServiceStatus("UP", "Redis replied PONG (timeout " + redisTimeoutMs + " ms)");
            }
            return new ServiceStatus("DOWN", "Unexpected Redis reply: " + pong);
        } catch (Exception ex) {
            return new ServiceStatus("DOWN", rootMessage(ex));
        }
    }

    private String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message == null || message.isBlank() ? current.getClass().getSimpleName() : message;
    }
}
