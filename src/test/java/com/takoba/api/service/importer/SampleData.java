package com.takoba.api.service.importer;

import org.springframework.jdbc.core.JdbcTemplate;

import java.net.URISyntaxException;
import java.nio.file.Path;
import java.sql.ResultSetMetaData;
import java.util.List;

/** Test helpers shared by the {@code *ImporterIT} classes. */
final class SampleData {

    private SampleData() {
    }

    /** Directory with the small sample files ({@code src/test/resources/sample-data}). */
    static Path dir() {
        try {
            return Path.of(SampleData.class.getResource("/sample-data").toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Runs {@code sql} and renders every row as its columns joined by {@code |}. */
    static List<String> rows(JdbcTemplate jdbc, String sql) {
        return jdbc.query(sql, (rs, rowNum) -> {
            ResultSetMetaData metaData = rs.getMetaData();
            StringBuilder row = new StringBuilder();
            for (int column = 1; column <= metaData.getColumnCount(); column++) {
                if (column > 1) {
                    row.append('|');
                }
                row.append(rs.getString(column));
            }
            return row.toString();
        });
    }
}
