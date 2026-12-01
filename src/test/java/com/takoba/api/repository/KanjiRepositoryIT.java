package com.takoba.api.repository;

import com.takoba.api.AbstractPostgresIT;
import com.takoba.api.model.Kanji;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
class KanjiRepositoryIT extends AbstractPostgresIT {

    @Autowired
    private KanjiRepository kanjiRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        jdbc.execute("""
                INSERT INTO kanji (literal, stroke_count, grade, jlpt, frequency, radical_number) VALUES
                    ('水', 4, 1, 5, 223, 85),
                    ('飲', 12, 3, 4, 510, 184),
                    ('汁', 5, 8, 2, NULL, 85);
                INSERT INTO kanji_meaning (kanji_literal, lang, text, position) VALUES
                    ('水', 'en', 'water', 0),
                    ('飲', 'en', 'drink water', 0),
                    ('汁', 'en', 'soup water', 0);
                """);
    }

    @Test
    void findByMeaning_ordersByFrequencyAscNullsLastAndRespectsLimit() {
        List<Kanji> results = kanjiRepository.findByMeaning("en", "%water%", 10);
        assertThat(results).extracting(Kanji::getLiteral).containsExactly("水", "飲", "汁");

        List<Kanji> limited = kanjiRepository.findByMeaning("en", "%water%", 2);
        assertThat(limited).extracting(Kanji::getLiteral).containsExactly("水", "飲");
    }
}
