package com.mediqueue.mediqueue.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.mediqueue.mediqueue.dto.HealthResponse;
import com.mediqueue.mediqueue.dto.HealthResponse.ServiceStatus;
import com.mediqueue.mediqueue.service.HealthService;

@ExtendWith(MockitoExtension.class)
class HealthControllerTest {

    @Mock
    private HealthService healthService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new HealthController(healthService)).build();
    }

    @Test
    void returnsOkWhenSystemIsUp() throws Exception {
        when(healthService.check()).thenReturn(new HealthResponse(
                "UP", "mediqueue", "1.0.0", Instant.parse("2026-12-15T10:00:00Z"),
                Map.of(
                        "database", new ServiceStatus("UP", "PostgreSQL 16.16 / database mediqueue_db"),
                        "redis", new ServiceStatus("UP", "Redis replied PONG"))));

        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.application").value("mediqueue"))
                .andExpect(jsonPath("$.components.database.status").value("UP"))
                .andExpect(jsonPath("$.components.redis.status").value("UP"));
    }

    @Test
    void returnsServiceUnavailableWhenSystemIsDown() throws Exception {
        when(healthService.check()).thenReturn(new HealthResponse(
                "DOWN", "mediqueue", "1.0.0", Instant.parse("2026-12-15T10:00:00Z"),
                Map.of(
                        "database", new ServiceStatus("DOWN", "Connection refused"),
                        "redis", new ServiceStatus("UP", "Redis replied PONG"))));

        mockMvc.perform(get("/api/health"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("DOWN"))
                .andExpect(jsonPath("$.components.database.status").value("DOWN"));
    }
}
