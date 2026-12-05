package com.takoba.api.controller;

import com.takoba.api.model.Entry;
import com.takoba.api.model.PitchAccent;
import com.takoba.api.repository.EntryRepository;
import com.takoba.api.repository.PitchAccentRepository;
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

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@WithMockUser
class SearchWordsIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private EntryRepository entryRepository;
    @Autowired
    private PitchAccentRepository pitchAccentRepository;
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
        jdbcTemplate.execute("DELETE FROM gloss");
        jdbcTemplate.execute("DELETE FROM sense");
        jdbcTemplate.execute("DELETE FROM entry_kana");
        jdbcTemplate.execute("DELETE FROM entry_kanji");
        pitchAccentRepository.deleteAll();
        entryRepository.deleteAll();

        Entry entry = new Entry();
        entry.setId(1000L);
        entry.setCommon(true);
        entryRepository.save(entry);

        jdbcTemplate.update("INSERT INTO entry_kanji (entry_id, text, is_common, position) VALUES (?, ?, ?, ?)", 1000L, "食べる", true, 0);
        jdbcTemplate.update("INSERT INTO entry_kana (entry_id, text, is_common, position) VALUES (?, ?, ?, ?)", 1000L, "たべる", true, 0);
        Long senseId = jdbcTemplate.queryForObject(
                "INSERT INTO sense (entry_id, position, pos) VALUES (?, ?, ?) RETURNING id",
                Long.class, 1000L, 0, "Ichidan verb"
        );
        jdbcTemplate.update("INSERT INTO gloss (sense_id, lang, text, position) VALUES (?, ?, ?, ?)", senseId, "eng", "to eat", 0);
        jdbcTemplate.update("INSERT INTO gloss (sense_id, lang, text, position) VALUES (?, ?, ?, ?)", senseId, "spa", "comer", 0);

        pitchAccentRepository.save(new PitchAccent(null, "食べる", "たべる", (short) 2));
    }

    @Test
    void searchWords_returns200WithMatchingEntryAndPitch() throws Exception {
        mockMvc.perform(post("/api/v1/search/words")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"食べる","language":"Spanish","no_english":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.words[0].reading.kanji").value("食べる"))
                .andExpect(jsonPath("$.words[0].reading.kana").value("たべる"))
                .andExpect(jsonPath("$.words[0].common").value(true))
                .andExpect(jsonPath("$.words[0].pitch[1].part").value("べ"))
                .andExpect(jsonPath("$.words[0].pitch[1].high").value(true))
                .andExpect(jsonPath("$.words[0].senses[0].language").value("Spanish"))
                .andExpect(jsonPath("$.words[0].senses[0].glosses[0]").value("comer"));
    }

    @Test
    void searchWords_returns400WhenQueryBlank() throws Exception {
        mockMvc.perform(post("/api/v1/search/words")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"   ","language":"Spanish","no_english":false}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.query").exists());
    }

    @Test
    void searchWords_worksWithoutTheOptionalNoEnglishField() throws Exception {
        // curl and Swagger users do not send no_english; a missing primitive used to fail with 400 under Jackson 3
        mockMvc.perform(post("/api/v1/search/words")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"食べる","language":"Spanish"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.words[0].reading.kanji").value("食べる"));
    }

    @Test
    void searchWords_inflectedTextFindsTheDictionaryForm() throws Exception {
        // "食べました" matches nothing directly; Kuromoji gives the base form 食べる, which is in the database
        mockMvc.perform(post("/api/v1/search/words")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"食べました","language":"Spanish"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.words[0].reading.kanji").value("食べる"));
    }
}
