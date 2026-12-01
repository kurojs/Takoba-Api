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
class JmdictImporterIT extends AbstractPostgresIT {

    private static final String NOUN = "noun (common) (futsuumeishi)";

    @Autowired
    private JmdictImporter importer;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void importsEveryEntryAndFlagsCommonOnesFromAnyPriorityTag() {
        assertThat(importer.importData(SampleData.dir())).isEqualTo(5);

        // 1358280: ichi1/news1 | 1000000: no priorities | 1500000: only its kanji "spec2" is common
        // 1600000: news2, ichi2, nf10 are not common | 1700000: gai1 and spec1 on kana
        assertThat(SampleData.rows(jdbc, "SELECT id, is_common::text FROM entry ORDER BY id"))
                .containsExactly(
                        "1000000|false",
                        "1358280|true",
                        "1500000|true",
                        "1600000|false",
                        "1700000|true");
    }

    @Test
    void storesKanjiAndKanaFormsWithPositionAndTheirOwnCommonFlag() {
        importer.importData(SampleData.dir());

        assertThat(SampleData.rows(jdbc,
                "SELECT entry_id, position, text, is_common::text FROM entry_kanji ORDER BY entry_id, position"))
                .containsExactly(
                        "1358280|0|食べる|true",
                        "1358280|1|喰べる|false",
                        "1500000|0|御飯|false",
                        "1500000|1|ご飯|true",
                        "1600000|0|犬|false");

        assertThat(SampleData.rows(jdbc,
                "SELECT entry_id, position, text, is_common::text FROM entry_kana ORDER BY entry_id, position"))
                .containsExactly(
                        "1000000|0|ヽ|false",
                        "1358280|0|たべる|true",
                        "1500000|0|ごはん|false",
                        "1600000|0|いぬ|false",
                        "1700000|0|テスト|true",
                        "1700000|1|てすと|true",
                        "1700000|2|ﾃｽﾄ|false");
    }

    @Test
    void expandsEntitiesJoinsPosValuesAndInheritsPosFromThePreviousSense() {
        importer.importData(SampleData.dir());

        assertThat(SampleData.rows(jdbc,
                "SELECT entry_id, position, coalesce(pos, '<null>') FROM sense ORDER BY entry_id, position"))
                .containsExactly(
                        "1000000|0|unclassified",
                        "1000000|1|unclassified",
                        "1358280|0|Ichidan verb; transitive verb",
                        "1358280|1|Ichidan verb; transitive verb",
                        "1500000|0|" + NOUN,
                        "1600000|0|<null>",
                        "1600000|1|" + NOUN,
                        "1600000|2|" + NOUN,
                        "1700000|0|" + NOUN);
    }

    @Test
    void readsGlossLanguageTextAndPosition() {
        importer.importData(SampleData.dir());

        assertThat(SampleData.rows(jdbc, """
                SELECT s.entry_id, s.position, g.position, g.lang, g.text
                FROM gloss g JOIN sense s ON s.id = g.sense_id
                ORDER BY s.entry_id, s.position, g.position
                """))
                .containsExactly(
                        "1000000|0|0|eng|repetition mark in katakana",
                        "1000000|1|0|dut|hitotsuten: teken dat herhaling aangeeft",
                        "1358280|0|0|eng|to eat",
                        "1358280|0|1|eng|to live on",
                        "1358280|0|2|spa|comer",
                        "1358280|1|0|eng|to live off (e.g. a salary)",
                        "1500000|0|0|eng|cooked rice",
                        "1500000|0|1|eng|meal",
                        "1600000|0|0|eng|dog",
                        "1600000|1|0|eng|spy",
                        "1600000|2|0|eng|lackey",
                        "1700000|0|0|eng|test");
    }

    @Test
    void runningTwiceGivesExactlyTheSameResult() {
        importer.importData(SampleData.dir());
        List<String> first = snapshot();

        // Stale data must be wiped by the TRUNCATE, not merged with the new import.
        jdbc.update("INSERT INTO entry (id, is_common) VALUES (999, false)");
        importer.importData(SampleData.dir());
        List<String> second = snapshot();

        assertThat(second).isNotEmpty().isEqualTo(first);
        assertThat(SampleData.rows(jdbc, "SELECT id FROM entry WHERE id = 999")).isEmpty();
    }

    @Test
    void leavesTheSenseIdentitySequenceReadyForLaterInserts() {
        importer.importData(SampleData.dir());

        // Sense ids are assigned explicitly during the import; a default-id insert must not collide.
        jdbc.update("INSERT INTO sense (entry_id, position, pos) VALUES (1000000, 5, 'extra')");

        assertThat(SampleData.rows(jdbc, "SELECT count(*) FROM sense")).containsExactly("10");
    }

    @Test
    void failsClearlyWhenTheDataFileIsMissing() {
        assertThatThrownBy(() -> importer.importData(Path.of("does-not-exist")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JMdict.gz");
    }

    private List<String> snapshot() {
        List<String> all = new ArrayList<>();
        all.addAll(SampleData.rows(jdbc, "SELECT id, is_common::text FROM entry ORDER BY id"));
        all.addAll(SampleData.rows(jdbc, "SELECT id, entry_id, position, text, is_common::text FROM entry_kanji ORDER BY id"));
        all.addAll(SampleData.rows(jdbc, "SELECT id, entry_id, position, text, is_common::text FROM entry_kana ORDER BY id"));
        all.addAll(SampleData.rows(jdbc, "SELECT id, entry_id, position, coalesce(pos, '<null>') FROM sense ORDER BY id"));
        all.addAll(SampleData.rows(jdbc, "SELECT id, sense_id, position, lang, text FROM gloss ORDER BY id"));
        return all;
    }
}
