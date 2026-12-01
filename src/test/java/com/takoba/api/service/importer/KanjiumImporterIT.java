package com.takoba.api.service.importer;

import com.takoba.api.AbstractPostgresIT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
@TestPropertySource(properties = "takoba.data-dir=target/test-classes/sample-data")
class KanjiumImporterIT extends AbstractPostgresIT {

    private static final String ROWS_IN_ORDER = "SELECT id, word, reading, downstep FROM pitch_accent ORDER BY id";

    @Autowired
    private KanjiumImporter importer;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void importsOneRowPerValidAccentInFileOrder() {
        assertThat(importer.importData(SampleData.dir())).isEqualTo(7);

        // 日本 "2,0": two rows, the first accent gets the lowest id.
        // 猫 "1,abc,-1,,3": non-numeric, negative and empty values are ignored.
        // かさかさ "(副)1,(形動)0": values with a part-of-speech tag are not plain integers, so no row.
        // お手前 "(名)2,(代)2,0": only the plain "0" is kept.
        // ねこ has an empty reading column (kana-only word): the word is used as the reading.
        assertThat(SampleData.rows(jdbc, ROWS_IN_ORDER))
                .containsExactly(
                        "1|日本|にほん|2",
                        "2|日本|にほん|0",
                        "3|猫|ねこ|1",
                        "4|猫|ねこ|3",
                        "5|お手前|おてまえ|0",
                        "6|ねこ|ねこ|0",
                        "7|橋|はし|2");
    }

    @Test
    void usesTheConfiguredDataDirWhenNoPathIsGiven() {
        // takoba.data-dir points at the sample files through @TestPropertySource.
        assertThat(importer.importData()).isEqualTo(7);
        assertThat(SampleData.rows(jdbc, "SELECT count(*) FROM pitch_accent")).containsExactly("7");
    }

    @Test
    void runningTwiceGivesExactlyTheSameResult() {
        importer.importData(SampleData.dir());
        List<String> first = SampleData.rows(jdbc, ROWS_IN_ORDER);

        jdbc.update("INSERT INTO pitch_accent (word, reading, downstep) VALUES ('stale', 'stale', 9)");
        importer.importData(SampleData.dir());
        List<String> second = SampleData.rows(jdbc, ROWS_IN_ORDER);

        assertThat(second).hasSize(7).isEqualTo(first);
        assertThat(SampleData.rows(jdbc, "SELECT id FROM pitch_accent WHERE word = 'stale'")).isEmpty();
    }
}
