package com.takoba.api.service.importer;

import org.springframework.jdbc.core.JdbcTemplate;

import javax.xml.stream.XMLInputFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Shared helpers for the importers: fixed-size JDBC batching, input file checks
 * and a hardened StAX factory.
 */
final class ImportSupport {

    /** Maximum number of rows sent to PostgreSQL per JDBC batch. */
    static final int BATCH_SIZE = 1000;

    private ImportSupport() {
    }

    /**
     * Executes {@code sql} for every row using {@link JdbcTemplate#batchUpdate} in batches of
     * {@link #BATCH_SIZE}, then clears {@code rows} so the buffer can be reused.
     *
     * @return the sum of the update counts reported by the driver (only positive counts)
     */
    static long batch(JdbcTemplate jdbc, String sql, List<Object[]> rows) {
        if (rows.isEmpty()) {
            return 0;
        }
        int[][] counts = jdbc.batchUpdate(sql, rows, BATCH_SIZE, (ps, row) -> {
            for (int i = 0; i < row.length; i++) {
                ps.setObject(i + 1, row[i]);
            }
        });
        long affected = 0;
        for (int[] chunk : counts) {
            for (int count : chunk) {
                if (count > 0) {
                    affected += count;
                }
            }
        }
        rows.clear();
        return affected;
    }

    /** Returns {@code file} or fails with a message that tells the user how to download the data. */
    static Path requireFile(Path file) {
        if (!Files.isRegularFile(file)) {
            throw new IllegalStateException("Required data file not found: " + file.toAbsolutePath()
                    + " (run scripts/download-data.sh first)");
        }
        return file;
    }

    /**
     * StAX factory that expands entity references into text and never touches external resources.
     * Internal DTD entities (JMdict's {@code &n;}, {@code &v1;}, ...) are still resolved.
     */
    static XMLInputFactory newXmlInputFactory() {
        XMLInputFactory factory = XMLInputFactory.newFactory();
        factory.setProperty(XMLInputFactory.IS_REPLACING_ENTITY_REFERENCES, true);
        factory.setProperty(XMLInputFactory.IS_COALESCING, true);
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, true);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        return factory;
    }
}
