package com.takoba.api.service.importer;

import com.takoba.api.AbstractPostgresIT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
class KanjidicImporterIT extends AbstractPostgresIT {

    private static final String KANJI_BY_STROKES = """
            SELECT literal, stroke_count, coalesce(grade::text, '-'), coalesce(jlpt::text, '-'),
                   coalesce(frequency::text, '-'), radical_number
            FROM kanji ORDER BY stroke_count
            """;

    private static final String JLPT_BY_STROKES =
            "SELECT literal, coalesce(jlpt::text, '-') FROM kanji ORDER BY stroke_count";

    @Autowired
    private KanjidicImporter kanjidicImporter;

    @Autowired
    private JlptImporter jlptImporter;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void importsKanjiUsingFirstStrokeCountClassicalRadicalAndNullableFields() {
        assertThat(kanjidicImporter.importData(SampleData.dir())).isEqualTo(4);

        // 逢 lists 10, 9, 11 strokes: only the first one counts.
        // 日 lists the nelson_c radical before the classical one: only the classical one counts.
        // jlpt is always NULL here (KANJIDIC2's own <jlpt> is the obsolete 4-level scale).
        assertThat(SampleData.rows(jdbc, KANJI_BY_STROKES))
                .containsExactly(
                        "日|4|1|-|1|72",
                        "亜|7|8|-|1509|7",
                        "逢|10|9|-|2116|162",
                        "鰯|18|-|-|-|195");
    }

    @Test
    void importsOnAndKunReadingsWithPositionPerTypeAcrossReadingGroups() {
        kanjidicImporter.importData(SampleData.dir());

        assertThat(SampleData.rows(jdbc, """
                SELECT r.kanji_literal, r.type, r.position, r.value
                FROM kanji_reading r JOIN kanji k ON k.literal = r.kanji_literal
                ORDER BY k.stroke_count, r.type, r.position
                """))
                .containsExactly(
                        "日|kun|0|ひ",
                        "日|kun|1|-び",
                        "日|kun|2|か",
                        "日|on|0|ニチ",
                        "日|on|1|ジツ",
                        "亜|kun|0|つ.ぐ",
                        "亜|on|0|ア",
                        "逢|kun|0|あ.う",
                        "鰯|kun|0|いわし");
    }

    @Test
    void importsOnlyEnEsFrPtMeaningsWithPositionPerLanguage() {
        kanjidicImporter.importData(SampleData.dir());

        // 亜 also has a German meaning in the sample, which must be dropped.
        assertThat(SampleData.rows(jdbc, """
                SELECT m.kanji_literal, m.lang, m.position, m.text
                FROM kanji_meaning m JOIN kanji k ON k.literal = m.kanji_literal
                ORDER BY k.stroke_count, m.lang, m.position
                """))
                .containsExactly(
                        "日|en|0|day",
                        "日|en|1|sun",
                        "日|en|2|Japan",
                        "日|en|3|counter for days",
                        "亜|en|0|Asia",
                        "亜|en|1|rank next",
                        "亜|en|2|come after",
                        "亜|en|3|-ous",
                        "亜|es|0|Asia",
                        "亜|fr|0|Asie",
                        "亜|fr|1|suivant",
                        "亜|pt|0|Ásia",
                        "亜|pt|1|próxima",
                        "逢|en|0|meeting",
                        "逢|en|1|tryst",
                        "逢|en|2|date",
                        "鰯|en|0|sardine",
                        "鰯|fr|0|sardine");
    }

    @Test
    void runningTwiceGivesExactlyTheSameResult() {
        kanjidicImporter.importData(SampleData.dir());
        List<String> first = snapshot();

        jdbc.update("INSERT INTO kanji (literal, stroke_count, radical_number) VALUES ('龍', 16, 212)");
        kanjidicImporter.importData(SampleData.dir());
        List<String> second = snapshot();

        assertThat(second).isNotEmpty().isEqualTo(first);
        assertThat(SampleData.rows(jdbc, "SELECT literal FROM kanji WHERE literal = '龍'")).isEmpty();
    }

    @Test
    void jlptImporterOnlyUpdatesExistingKanjiAndIgnoresInvalidLevels() {
        kanjidicImporter.importData(SampleData.dir());
        assertThat(SampleData.rows(jdbc, JLPT_BY_STROKES)).containsExactly("日|-", "亜|-", "逢|-", "鰯|-");
        long meaningsBefore = count("kanji_meaning");
        long readingsBefore = count("kanji_reading");

        // The sample JSON also has 龍 (not in the table: no row is created) and 逢 with level 9 (invalid: skipped).
        assertThat(jlptImporter.importData(SampleData.dir())).isEqualTo(3);

        assertThat(SampleData.rows(jdbc, JLPT_BY_STROKES)).containsExactly("日|5", "亜|1", "逢|-", "鰯|2");
        assertThat(count("kanji")).isEqualTo(4);
        assertThat(count("kanji_meaning")).isEqualTo(meaningsBefore);
        assertThat(count("kanji_reading")).isEqualTo(readingsBefore);
    }

    @Test
    void jlptImporterIsIdempotentAndKanjidicImporterResetsItsLevels() {
        kanjidicImporter.importData(SampleData.dir());
        jlptImporter.importData(SampleData.dir());
        List<String> first = SampleData.rows(jdbc, JLPT_BY_STROKES);

        jlptImporter.importData(SampleData.dir());
        assertThat(SampleData.rows(jdbc, JLPT_BY_STROKES)).isEqualTo(first);

        // Re-importing KANJIDIC2 rebuilds the table, so JlptImporter has to be run again afterwards.
        kanjidicImporter.importData(SampleData.dir());
        assertThat(SampleData.rows(jdbc, JLPT_BY_STROKES)).containsExactly("日|-", "亜|-", "逢|-", "鰯|-");
    }

    private long count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class);
    }

    private List<String> snapshot() {
        List<String> all = new ArrayList<>();
        all.addAll(SampleData.rows(jdbc, KANJI_BY_STROKES));
        all.addAll(SampleData.rows(jdbc, "SELECT id, kanji_literal, type, position, value FROM kanji_reading ORDER BY id"));
        all.addAll(SampleData.rows(jdbc, "SELECT id, kanji_literal, lang, position, text FROM kanji_meaning ORDER BY id"));
        return all;
    }
}
