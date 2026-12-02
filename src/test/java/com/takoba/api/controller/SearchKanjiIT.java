package com.takoba.api.controller;

import com.takoba.api.model.Kanji;
import com.takoba.api.repository.KanjiRepository;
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
@AutoConfigureMockMvc
@Testcontainers
@WithMockUser
class SearchKanjiIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private KanjiRepository kanjiRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("takoba.import-on-startup", () -> "false");
    }

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("DELETE FROM kanji_reading");
        jdbcTemplate.execute("DELETE FROM kanji_meaning");
        kanjiRepository.deleteAll();

        Kanji rare = createKanji("滝", (short) 13, 1800, (short) 85);
        Kanji common = createKanji("水", (short) 4, 223, (short) 85);
        kanjiRepository.saveAll(List.of(rare, common));

        jdbcTemplate.update("INSERT INTO kanji_meaning (kanji_literal, lang, text, position) VALUES (?, ?, ?, ?)", "滝", "en", "waterfall", 0);
        jdbcTemplate.update("INSERT INTO kanji_meaning (kanji_literal, lang, text, position) VALUES (?, ?, ?, ?)", "水", "en", "water", 0);
        jdbcTemplate.update("INSERT INTO kanji_reading (kanji_literal, type, value, position) VALUES (?, ?, ?, ?)", "水", "kun", "みず", 0);
    }

    @Test
    void searchKanji_byMeaning_ordersByFrequencyAscAndReturns200() throws Exception {
        mockMvc.perform(post("/api/v1/search/kanji")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"water","language":"Spanish"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kanji[0].literal").value("水"))
                .andExpect(jsonPath("$.kanji[0].stroke_count").value(4))
                .andExpect(jsonPath("$.kanji[0].radical").value("水"))
                .andExpect(jsonPath("$.kanji[1].literal").value("滝"));
    }

    @Test
    void searchKanji_returns400WhenQueryBlank() throws Exception {
        mockMvc.perform(post("/api/v1/search/kanji")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"","language":"Spanish"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.query").value("Query cannot be blank"));
    }

    private Kanji createKanji(String literal, short strokes, Integer freq, short radical) {
        Kanji k = new Kanji();
        k.setLiteral(literal);
        k.setStrokeCount(strokes);
        k.setFrequency(freq);
        k.setRadicalNumber(radical);
        return k;
    }
}
