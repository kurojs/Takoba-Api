package com.takoba.api.service.importer;

import com.takoba.api.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Imports Kanjium's {@code accents.txt} ({@code word \t reading \t accents}) into {@code pitch_accent}.
 * One row is stored per valid accent, in file order, so the first accent gets the lowest id.
 */
@Component
public class KanjiumImporter {

    private static final Logger log = LoggerFactory.getLogger(KanjiumImporter.class);

    static final String FILE_NAME = "accents.txt";

    private static final String TRUNCATE = "TRUNCATE TABLE pitch_accent RESTART IDENTITY CASCADE";
    private static final String INSERT = "INSERT INTO pitch_accent (word, reading, downstep) VALUES (?, ?, ?)";

    private final JdbcTemplate jdbc;
    private final AppProperties properties;

    public KanjiumImporter(JdbcTemplate jdbc, AppProperties properties) {
        this.jdbc = jdbc;
        this.properties = properties;
    }

    @Transactional
    public long importData() {
        return importData(properties.dataDir());
    }

    /**
     * @param dataDir directory that contains {@code accents.txt}
     * @return the number of pitch accent rows imported
     */
    @Transactional
    public long importData(Path dataDir) {
        Path file = ImportSupport.requireFile(dataDir.resolve(FILE_NAME));
        log.info("Importing Kanjium pitch accents from {}", file.toAbsolutePath());

        jdbc.execute(TRUNCATE);

        List<Object[]> rows = new ArrayList<>(ImportSupport.BATCH_SIZE);
        long imported = 0;
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] columns = line.split("\t", -1);
                if (columns.length < 3 || columns[0].isEmpty()) {
                    continue;
                }
                String word = columns[0];
                // Kanjium leaves the reading empty when the word is already written in kana.
                String reading = columns[1].isEmpty() ? word : columns[1];

                for (String token : columns[2].split(",")) {
                    Short downstep = parseDownstep(token);
                    if (downstep == null) {
                        continue;
                    }
                    rows.add(new Object[]{word, reading, downstep});
                    imported++;
                    if (rows.size() >= ImportSupport.BATCH_SIZE) {
                        ImportSupport.batch(jdbc, INSERT, rows);
                    }
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read " + file, e);
        }
        ImportSupport.batch(jdbc, INSERT, rows);

        log.info("Kanjium import finished: {} pitch accents", imported);
        return imported;
    }

    /** @return the downstep, or {@code null} when the token is not a valid integer {@code >= 0} */
    private static Short parseDownstep(String token) {
        try {
            int value = Integer.parseInt(token.trim());
            return (value >= 0 && value <= Short.MAX_VALUE) ? (short) value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
