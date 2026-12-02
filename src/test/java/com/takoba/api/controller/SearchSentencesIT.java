package com.takoba.api.controller;

import com.takoba.api.model.Sentence;
import com.takoba.api.repository.SentenceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Testcontainers
@AutoConfigureMockMvc
@WithMockUser
class SearchSentencesIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SentenceRepository sentenceRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void registerDynamicProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("takoba.import-on-startup", () -> "false");
    }

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("DELETE FROM sentence_link");
        sentenceRepository.deleteAll();

        Sentence longJpn = new Sentence(1L, "jpn", "私は毎日冷たい水を飲みます。");
        Sentence shortJpn = new Sentence(2L, "jpn", "水を飲む。");
        Sentence spaTrans = new Sentence(10L, "spa", "Bebo agua.");
        Sentence engTrans = new Sentence(11L, "eng", "I drink water.");
        sentenceRepository.saveAll(List.of(longJpn, shortJpn, spaTrans, engTrans));

        jdbcTemplate.update("INSERT INTO sentence_link (sentence_id, translation_id) VALUES (?, ?)", 2L, 10L);
        jdbcTemplate.update("INSERT INTO sentence_link (sentence_id, translation_id) VALUES (?, ?)", 1L, 11L);
    }

    @Test
    void searchSentences_ordersShortestFirstAndReturns200() throws Exception {
        mockMvc.perform(post("/api/v1/search/sentences")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"水","language":"Spanish","no_english":false}
                                """)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sentences[0].content").value("水を飲む。"))
                .andExpect(jsonPath("$.sentences[0].translation").value("Bebo agua."))
                .andExpect(jsonPath("$.sentences[1].content").value("私は毎日冷たい水を飲みます。"))
                .andExpect(jsonPath("$.sentences[1].translation").value("I drink water."));
    }

    @Test
    void searchSentences_400WhenQueryIsEmpty() throws Exception {
        mockMvc.perform(post("/api/v1/search/sentences")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"","language":"Spanish","no_english":false}
                                """)
                        .with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.query").value("Query cannot be blank"));
    }
}
