package com.takoba.api.controller;

import com.takoba.api.AbstractPostgresIT;
import com.takoba.api.service.client.GeminiClient;
import com.takoba.api.service.exception.ExternalServiceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class AiControllerIT extends AbstractPostgresIT {

    private static final String BODY = """
            {"query":"食べる","model":"gemini-2.5-flash","language":"Spanish"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GeminiClient geminiClient;

    @Test
    void explain_returns200WithTheMarkdown() throws Exception {
        when(geminiClient.generate(eq("gemini-2.5-flash"), eq("user-key"), anyList()))
                .thenReturn("# 食べる\n\nComer.");

        mockMvc.perform(post("/api/v1/ai/explain")
                        .header("X-Gemini-Key", "user-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.markdown").value("# 食べる\n\nComer."));
    }

    @Test
    void explain_returns400WhenTheKeyHeaderIsMissing() throws Exception {
        mockMvc.perform(post("/api/v1/ai/explain")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Missing required header: X-Gemini-Key"));
    }

    @Test
    void explain_returns400WhenTheKeyHeaderIsBlank() throws Exception {
        mockMvc.perform(post("/api/v1/ai/explain")
                        .header("X-Gemini-Key", " ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").exists());
    }

    @Test
    void explain_returns400WhenTheModelHasCharactersThatCouldAlterTheGeminiUrl() throws Exception {
        mockMvc.perform(post("/api/v1/ai/explain")
                        .header("X-Gemini-Key", "user-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"食べる","model":"x/../y?z=1","language":"Spanish"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.model").value("Model must be a valid model identifier"));
    }

    @Test
    void explain_returns400WhenTheQueryIsBlank() throws Exception {
        mockMvc.perform(post("/api/v1/ai/explain")
                        .header("X-Gemini-Key", "user-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":" ","model":"gemini-2.5-flash","language":"Spanish"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.query").value("Query cannot be blank"));
    }

    @Test
    void explain_returns502WithoutLeakingTheKeyWhenGeminiFails() throws Exception {
        when(geminiClient.generate(eq("gemini-2.5-flash"), eq("bad-key"), anyList()))
                .thenThrow(new ExternalServiceException("Gemini API error (403)"));

        mockMvc.perform(post("/api/v1/ai/explain")
                        .header("X-Gemini-Key", "bad-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").value("Gemini API error (403)"));
    }
}
