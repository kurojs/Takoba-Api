package com.takoba.api.service.importer;

import com.takoba.api.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Fills {@code kanji.jlpt} from {@code JLPT_kanji_ALL.json} (a flat {@code {"literal": level}} object).
 * Never truncates or inserts: it only updates rows created by {@link KanjidicImporter}.
 */
@Component
public class JlptImporter {

    private static final Logger log = LoggerFactory.getLogger(JlptImporter.class);

    static final String FILE_NAME = "JLPT_kanji_ALL.json";

    private static final String UPDATE = "UPDATE kanji SET jlpt = ? WHERE literal = ?";

    private final JdbcTemplate jdbc;
    private final AppProperties properties;
    private final ObjectMapper objectMapper;

    public JlptImporter(JdbcTemplate jdbc, AppProperties properties, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public long importData() {
        return importData(properties.dataDir());
    }

    /**
     * @param dataDir directory that contains {@code JLPT_kanji_ALL.json}
     * @return the number of kanji rows whose {@code jlpt} was set
     */
    @Transactional
    public long importData(Path dataDir) {
        Path file = ImportSupport.requireFile(dataDir.resolve(FILE_NAME));
        log.info("Importing JLPT levels from {}", file.toAbsolutePath());

        Map<String, Integer> levels;
        try (InputStream in = Files.newInputStream(file)) {
            levels = objectMapper.readValue(in, new TypeReference<Map<String, Integer>>() {
            });
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read " + file, e);
        }

        List<Object[]> rows = new ArrayList<>(levels.size());
        for (Map.Entry<String, Integer> level : levels.entrySet()) {
            Integer value = level.getValue();
            if (value == null || value < 1 || value > 5) {
                log.warn("Ignoring JLPT level {} for '{}': must be between 1 and 5", value, level.getKey());
                continue;
            }
            rows.add(new Object[]{value.shortValue(), level.getKey()});
        }

        long updated = ImportSupport.batch(jdbc, UPDATE, rows);
        log.info("JLPT import finished: {} kanji updated ({} entries in file)", updated, levels.size());
        return updated;
    }
}
