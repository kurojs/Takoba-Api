package com.takoba.api.controller;

import com.takoba.api.AbstractPostgresIT;
import com.takoba.api.service.client.GoogleTranslateClient;
import com.takoba.api.service.exception.ExternalServiceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class TranslateControllerIT extends AbstractPostgresIT {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GoogleTranslateClient googleTranslateClient;

    @Test
    void translate_returns200WithTheTranslation() throws Exception {
        when(googleTranslateClient.translate("こんにちは", "ja", "es")).thenReturn("Hola");

        mockMvc.perform(post("/api/v1/translate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text":"こんにちは","source":"ja","target":"es"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.translation").value("Hola"));
    }

    @Test
    void translate_returns400WhenTheTargetIsNotALanguageCode() throws Exception {
        mockMvc.perform(post("/api/v1/translate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text":"hello","source":"en","target":"auto"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.target").value("Target must be a valid language code"));
    }

    @Test
    void translate_returns400WhenTheTextIsBlank() throws Exception {
        mockMvc.perform(post("/api/v1/translate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text":"  ","source":"auto","target":"es"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.text").value("Text cannot be blank"));
    }

    @Test
    void translate_returns502WhenGoogleIsUnavailable() throws Exception {
        when(googleTranslateClient.translate("sin servicio", "auto", "en"))
                .thenThrow(new ExternalServiceException("Google Translate is unavailable"));

        mockMvc.perform(post("/api/v1/translate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text":"sin servicio","source":"auto","target":"en"}
                                """))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").value("Google Translate is unavailable"));
    }
}
