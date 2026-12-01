package com.takoba.api.service.importer;

import com.takoba.api.config.AppProperties;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Imports Tatoeba sentences (10 languages) and the Japanese-to-translation links.
 * Only links whose source is a Japanese sentence and whose target was loaded are kept.
 */
@Component
public class TatoebaImporter {

    private static final Logger log = LoggerFactory.getLogger(TatoebaImporter.class);

    static final String DIRECTORY = "tatoeba";
    static final String LINKS_ARCHIVE = "links.tar.bz2";
    static final String LINKS_ENTRY = "links.csv";
    static final String JAPANESE = "jpn";
    static final List<String> LANGUAGES =
            List.of("jpn", "eng", "spa", "deu", "fra", "rus", "nld", "swe", "hun", "slv");

    private static final String TRUNCATE = "TRUNCATE TABLE sentence, sentence_link RESTART IDENTITY CASCADE";
    private static final String INSERT_SENTENCE = "INSERT INTO sentence (id, lang, text) VALUES (?, ?, ?)";
    private static final String INSERT_LINK =
            "INSERT INTO sentence_link (sentence_id, translation_id) VALUES (?, ?) "
                    + "ON CONFLICT (sentence_id, translation_id) DO NOTHING";

    private static final int BUFFER_SIZE = 1 << 16;

    private final JdbcTemplate jdbc;
    private final AppProperties properties;

    public TatoebaImporter(JdbcTemplate jdbc, AppProperties properties) {
        this.jdbc = jdbc;
        this.properties = properties;
    }

    @Transactional
    public long importData() {
        return importData(properties.dataDir());
    }

    /**
     * @param dataDir directory that contains the {@code tatoeba/} folder
     * @return the number of sentences imported
     */
    @Transactional
    public long importData(Path dataDir) {
        Path directory = dataDir.resolve(DIRECTORY);
        log.info("Importing Tatoeba from {}", directory.toAbsolutePath());

        jdbc.execute(TRUNCATE);

        Set<Long> japaneseIds = new HashSet<>();
        Set<Long> loadedIds = new HashSet<>();
        long sentences = 0;
        for (String lang : LANGUAGES) {
            Path file = ImportSupport.requireFile(directory.resolve(lang + "_sentences.tsv.bz2"));
            long count = loadSentences(file, lang, japaneseIds, loadedIds);
            log.info("Tatoeba: {} '{}' sentences", count, lang);
            sentences += count;
        }

        long links = loadLinks(ImportSupport.requireFile(directory.resolve(LINKS_ARCHIVE)), japaneseIds, loadedIds);

        log.info("Tatoeba import finished: {} sentences, {} links", sentences, links);
        return sentences;
    }

    private long loadSentences(Path file, String lang, Set<Long> japaneseIds, Set<Long> loadedIds) {
        List<Object[]> rows = new ArrayList<>(ImportSupport.BATCH_SIZE);
        long count = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new BZip2CompressorInputStream(new BufferedInputStream(Files.newInputStream(file), BUFFER_SIZE), true),
                StandardCharsets.UTF_8), BUFFER_SIZE)) {
            String line;
            while ((line = reader.readLine()) != null) {
                // id \t lang \t text
                int firstTab = line.indexOf('\t');
                int secondTab = firstTab < 0 ? -1 : line.indexOf('\t', firstTab + 1);
                if (secondTab < 0) {
                    continue;
                }
                long id;
                try {
                    id = Long.parseLong(line, 0, firstTab, 10);
                } catch (NumberFormatException e) {
                    continue;
                }
                rows.add(new Object[]{id, lang, line.substring(secondTab + 1)});
                loadedIds.add(id);
                if (JAPANESE.equals(lang)) {
                    japaneseIds.add(id);
                }
                count++;
                if (rows.size() >= ImportSupport.BATCH_SIZE) {
                    ImportSupport.batch(jdbc, INSERT_SENTENCE, rows);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read " + file, e);
        }
        ImportSupport.batch(jdbc, INSERT_SENTENCE, rows);
        return count;
    }

    private long loadLinks(Path archive, Set<Long> japaneseIds, Set<Long> loadedIds) {
        try (InputStream raw = new BufferedInputStream(Files.newInputStream(archive), BUFFER_SIZE);
             TarArchiveInputStream tar = new TarArchiveInputStream(new BZip2CompressorInputStream(raw, true))) {
            TarArchiveEntry entry;
            while ((entry = tar.getNextEntry()) != null) {
                if (entry.isFile() && entry.getName().endsWith(LINKS_ENTRY)) {
                    return readLinks(new BufferedReader(new InputStreamReader(tar, StandardCharsets.UTF_8), BUFFER_SIZE),
                            japaneseIds, loadedIds);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read " + archive, e);
        }
        throw new IllegalStateException(LINKS_ENTRY + " not found inside " + archive);
    }

    private long readLinks(BufferedReader reader, Set<Long> japaneseIds, Set<Long> loadedIds) throws IOException {
        List<Object[]> rows = new ArrayList<>(ImportSupport.BATCH_SIZE);
        long kept = 0;
        long lines = 0;
        String line;
        while ((line = reader.readLine()) != null) {
            lines++;
            // sentence_id \t translation_id
            int tab = line.indexOf('\t');
            if (tab < 0) {
                continue;
            }
            long sentenceId;
            long translationId;
            try {
                sentenceId = Long.parseLong(line, 0, tab, 10);
                translationId = Long.parseLong(line, tab + 1, line.length(), 10);
            } catch (NumberFormatException e) {
                continue;
            }
            if (sentenceId == translationId
                    || !japaneseIds.contains(sentenceId)
                    || !loadedIds.contains(translationId)) {
                continue;
            }
            rows.add(new Object[]{sentenceId, translationId});
            kept++;
            if (rows.size() >= ImportSupport.BATCH_SIZE) {
                ImportSupport.batch(jdbc, INSERT_LINK, rows);
            }
        }
        ImportSupport.batch(jdbc, INSERT_LINK, rows);
        log.info("Tatoeba: kept {} of {} link lines", kept, lines);
        return kept;
    }
}
