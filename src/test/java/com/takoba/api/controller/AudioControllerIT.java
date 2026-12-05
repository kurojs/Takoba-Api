package com.takoba.api.controller;

import com.takoba.api.AbstractPostgresIT;
import com.takoba.api.service.client.PodAudioClient;
import com.takoba.api.service.exception.ExternalServiceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class AudioControllerIT extends AbstractPostgresIT {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PodAudioClient podAudioClient;

    @Test
    void word_returns200WithAudioBytesAndCacheHeaders() throws Exception {
        byte[] audio = new byte[]{10, 20, 30, 40};
        when(podAudioClient.fetch("食べる", "たべる")).thenReturn(Optional.of(audio));

        mockMvc.perform(get("/api/v1/audio/word")
                        .param("kanji", "食べる")
                        .param("kana", "たべる"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "audio/mpeg"))
                .andExpect(header().string("Cache-Control", containsString("max-age=604800")))
                .andExpect(content().bytes(audio));
    }

    @Test
    void word_acceptsAWordWithoutKanji() throws Exception {
        byte[] audio = new byte[]{1, 2, 3};
        when(podAudioClient.fetch("", "ねこ")).thenReturn(Optional.of(audio));

        mockMvc.perform(get("/api/v1/audio/word").param("kana", "ねこ"))
                .andExpect(status().isOk())
                .andExpect(content().bytes(audio));
    }

    @Test
    void word_returns404WhenThereIsNoAudio() throws Exception {
        when(podAudioClient.fetch("謎", "なぞ")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/audio/word")
                        .param("kanji", "謎")
                        .param("kana", "なぞ"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("No JapanesePod101 audio found for this word"));
    }

    @Test
    void word_returns400WhenKanaIsMissing() throws Exception {
        mockMvc.perform(get("/api/v1/audio/word").param("kanji", "猫"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Missing required parameter: kana"));
    }

    @Test
    void word_returns400WhenKanaIsBlank() throws Exception {
        mockMvc.perform(get("/api/v1/audio/word").param("kana", "  "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.kana").value("kana cannot be blank"));
    }

    @Test
    void word_returns400WhenKanaIsTooLong() throws Exception {
        mockMvc.perform(get("/api/v1/audio/word").param("kana", "あ".repeat(51)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.kana").value("kana cannot exceed 50 characters"));
    }

    @Test
    void word_returns502WhenJapanesePod101IsUnreachable() throws Exception {
        when(podAudioClient.fetch("犬", "いぬ"))
                .thenThrow(new ExternalServiceException("JapanesePod101 is unreachable"));

        mockMvc.perform(get("/api/v1/audio/word")
                        .param("kanji", "犬")
                        .param("kana", "いぬ"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").value("JapanesePod101 is unreachable"));
    }
}
