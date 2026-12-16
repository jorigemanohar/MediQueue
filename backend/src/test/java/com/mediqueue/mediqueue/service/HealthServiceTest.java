package com.mediqueue.mediqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.mediqueue.mediqueue.dto.HealthResponse;

@ExtendWith(MockitoExtension.class)
class HealthServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private StringRedisTemplate redisTemplate;

    private HealthService healthService;

    @BeforeEach
    void setUp() {
        healthService = new HealthService(jdbcTemplate, redisTemplate, 1500);
    }

    private void stubDatabaseUp() {
        when(jdbcTemplate.queryForObject(anyString(), eq(String.class)))
                .thenAnswer(invocation -> {
                    String sql = invocation.getArgument(0, String.class);
                    return sql.contains("server_version") ? "16.16" : "mediqueue_db";
                });
    }

    private void stubRedisUp() {
        when(redisTemplate.execute(ArgumentMatchers.<RedisCallback<String>>any())).thenReturn("PONG");
    }

    @Test
    void reportsUpWhenDatabaseAndRedisAreReachable() {
        stubDatabaseUp();
        stubRedisUp();

        HealthResponse response = healthService.check();

        assertThat(response.status()).isEqualTo("UP");
        assertThat(response.components().get("database").status()).isEqualTo("UP");
        assertThat(response.components().get("database").detail()).contains("PostgreSQL 16.16", "mediqueue_db");
        assertThat(response.components().get("redis").status()).isEqualTo("UP");
    }

    @Test
    void reportsDegradedWhenOnlyRedisIsDown() {
        stubDatabaseUp();
        when(redisTemplate.execute(ArgumentMatchers.<RedisCallback<String>>any()))
                .thenThrow(new RedisConnectionFailureException("Unable to connect to localhost:6379"));

        HealthResponse response = healthService.check();

        assertThat(response.status()).isEqualTo("DEGRADED");
        assertThat(response.components().get("database").status()).isEqualTo("UP");
        assertThat(response.components().get("redis").status()).isEqualTo("DOWN");
        assertThat(response.components().get("redis").detail()).contains("localhost:6379");
    }

    @Test
    void reportsDownWhenDatabaseIsUnreachable() {
        when(jdbcTemplate.queryForObject(anyString(), eq(String.class)))
                .thenThrow(new CannotGetJdbcConnectionException("Connection refused", new IllegalStateException("refused")));
        stubRedisUp();

        HealthResponse response = healthService.check();

        assertThat(response.status()).isEqualTo("DOWN");
        assertThat(response.components().get("database").status()).isEqualTo("DOWN");
        assertThat(response.components().get("database").detail()).contains("refused");
    }
}
