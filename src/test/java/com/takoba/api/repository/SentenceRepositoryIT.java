package com.takoba.api.repository;

import com.takoba.api.AbstractPostgresIT;
import com.takoba.api.model.Sentence;
import com.takoba.api.model.SentenceLink;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
class SentenceRepositoryIT extends AbstractPostgresIT {

    @Autowired
    private SentenceRepository sentenceRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        jdbc.execute("""
                INSERT INTO sentence (id, lang, text) VALUES
                    (1, 'jpn', '毎日水を飲みます。'),
                    (2, 'jpn', '水を飲む。'),
                    (3, 'eng', 'I drink water.'),
                    (4, 'spa', 'Bebo agua.');
                INSERT INTO sentence_link (sentence_id, translation_id) VALUES
                    (2, 3),
                    (2, 4);
                """);
    }

    @Test
    void findJapaneseContaining_ordersByLengthAscAndRespectsLimit() {
        List<Sentence> results = sentenceRepository.findJapaneseContaining("%水を%", 10);
        assertThat(results).extracting(Sentence::getId).containsExactly(2L, 1L);

        List<Sentence> limited = sentenceRepository.findJapaneseContaining("%水を%", 1);
        assertThat(limited).extracting(Sentence::getId).containsExactly(2L);
    }

    @Test
    void findLinks_fetchesTranslationsFilteredByLangs() {
        List<SentenceLink> links = sentenceRepository.findLinks(List.of(2L), List.of("spa"));
        assertThat(links).hasSize(1);
        assertThat(links.get(0).getTranslation().getText()).isEqualTo("Bebo agua.");
    }
}
