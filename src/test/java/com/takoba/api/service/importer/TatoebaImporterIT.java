package com.takoba.api.service.importer;

import com.takoba.api.AbstractPostgresIT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Transactional
class TatoebaImporterIT extends AbstractPostgresIT {

    @Autowired
    private TatoebaImporter importer;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void importsSentencesOfAllTenLanguages() {
        assertThat(importer.importData(SampleData.dir())).isEqualTo(14);

        assertThat(SampleData.rows(jdbc, "SELECT lang, count(*) FROM sentence GROUP BY lang ORDER BY lang"))
                .containsExactly(
                        "deu|1", "eng|3", "fra|1", "hun|1", "jpn|3",
                        "nld|1", "rus|1", "slv|1", "spa|1", "swe|1");
        assertThat(SampleData.rows(jdbc, "SELECT id, lang, text FROM sentence WHERE id IN (1, 40, 50) ORDER BY id"))
                .containsExactly(
                        "1|jpn|猫が好きです。",
                        "40|fra|J'aime les chats.",
                        "50|rus|Я люблю кошек.");
    }

    @Test
    void keepsOnlyLinksFromJapaneseSentencesToLoadedTranslationsAndSkipsSelfLinksAndDuplicates() {
        importer.importData(SampleData.dir());

        // links.csv also has: 10->1 (source is not Japanese), 1->999 (translation not loaded),
        // 1->1 (self link), 999->10 (unknown source), a repeated 1->10 and malformed lines.
        assertThat(SampleData.rows(jdbc,
                "SELECT sentence_id, translation_id FROM sentence_link ORDER BY sentence_id, translation_id"))
                .containsExactly("1|10", "1|20", "1|30", "2|11");
    }

    @Test
    void runningTwiceGivesExactlyTheSameResult() {
        importer.importData(SampleData.dir());
        List<String> first = snapshot();

        jdbc.update("INSERT INTO sentence (id, lang, text) VALUES (777, 'eng', 'stale')");
        importer.importData(SampleData.dir());
        List<String> second = snapshot();

        assertThat(second).isNotEmpty().isEqualTo(first);
        assertThat(SampleData.rows(jdbc, "SELECT id FROM sentence WHERE id = 777")).isEmpty();
    }

    @Test
    void failsClearlyWhenALanguageFileIsMissing() {
        assertThatThrownBy(() -> importer.importData(Path.of("does-not-exist")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("jpn_sentences.tsv.bz2");
    }

    private List<String> snapshot() {
        List<String> all = new ArrayList<>();
        all.addAll(SampleData.rows(jdbc, "SELECT id, lang, text FROM sentence ORDER BY id"));
        all.addAll(SampleData.rows(jdbc, "SELECT id, sentence_id, translation_id FROM sentence_link ORDER BY id"));
        return all;
    }
}
