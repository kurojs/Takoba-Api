package com.takoba.api.controller;

import com.takoba.api.AbstractPostgresIT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Runs the real filter chain with a limit of 2 requests per minute (own Spring context).
 */
@AutoConfigureMockMvc
@TestPropertySource(properties = "takoba.rate-limit.per-minute=2")
class RateLimitIT extends AbstractPostgresIT {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void thirdRequestInTheSameMinuteGets429WithRetryAfter_andHealthIsNeverLimited() throws Exception {
        mockMvc.perform(get("/api/v1/kanji/{literal}/strokes", "水")); // 200 or 404, it still counts
        mockMvc.perform(get("/api/v1/kanji/{literal}/strokes", "水"));

        mockMvc.perform(get("/api/v1/kanji/{literal}/strokes", "水"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.status").value(429));

        // /actuator/health is excluded: it keeps answering even after the limit is exceeded
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        }
    }
}
