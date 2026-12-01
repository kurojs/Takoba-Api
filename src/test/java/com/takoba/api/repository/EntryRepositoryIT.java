package com.takoba.api.repository;

import com.takoba.api.AbstractPostgresIT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
class EntryRepositoryIT extends AbstractPostgresIT {

    @Autowired
    private EntryRepository entryRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        jdbc.execute("""
                INSERT INTO entry (id, is_common) VALUES (100, true), (200, false), (300, true), (400, true);
                INSERT INTO entry_kanji (entry_id, text, is_common, position) VALUES
                    (100, '食べる', true, 0),
                    (200, '食べる', false, 0),
                    (300, '食べ物', true, 0),
                    (400, '大食い', true, 0);
                INSERT INTO entry_kana (entry_id, text, is_common, position) VALUES
                    (100, 'たべる', true, 0),
                    (200, 'たべる', false, 0),
                    (300, 'たべもの', true, 0),
                    (400, 'おおぐい', true, 0);
                INSERT INTO sense (id, entry_id, position, pos) VALUES
                    (1, 100, 0, 'verb'),
                    (2, 200, 0, 'verb'),
                    (3, 300, 0, 'noun');
                INSERT INTO gloss (sense_id, lang, text, position) VALUES
                    (1, 'eng', 'to eat', 0),
                    (2, 'eng', 'to eat (archaic)', 0),
                    (3, 'eng', 'food to eat', 0);
                """);
    }

    @Test
    void findIdsByFormExact_ordersByCommonDescAndRespectsLimit() {
        assertThat(entryRepository.findIdsByFormExact("食べる", 10)).containsExactly(100L, 200L);
        assertThat(entryRepository.findIdsByFormExact("食べる", 1)).containsExactly(100L);
    }

    @Test
    void findIdsByFormPrefix_matchesPrefixAndRespectsOrderAndLimit() {
        assertThat(entryRepository.findIdsByFormPrefix("食べ%", 10)).containsExactly(100L, 300L, 200L);
        assertThat(entryRepository.findIdsByFormPrefix("食べ%", 2)).containsExactly(100L, 300L);
    }

    @Test
    void findIdsByFormContains_matchesSubstringAndRespectsLimit() {
        assertThat(entryRepository.findIdsByFormContains("%食%", 10)).containsExactly(100L, 300L, 400L, 200L);
        assertThat(entryRepository.findIdsByFormContains("%食%", 2)).containsExactly(100L, 300L);
    }

    @Test
    void findIdsByGloss_ordersExactMatchFirstThenCommon() {
        List<Long> ids = entryRepository.findIdsByGloss("eng", "%to eat%", 10);
        assertThat(ids).containsExactly(100L, 300L, 200L);
        assertThat(entryRepository.findIdsByGloss("eng", "%to eat%", 1)).containsExactly(100L);
    }
}
