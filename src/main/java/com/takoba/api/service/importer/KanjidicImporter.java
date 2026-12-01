package com.takoba.api.service.importer;

import com.takoba.api.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;

import static javax.xml.stream.XMLStreamConstants.END_ELEMENT;
import static javax.xml.stream.XMLStreamConstants.START_ELEMENT;

/**
 * Imports {@code kanjidic2.xml.gz} into {@code kanji}, {@code kanji_reading} and {@code kanji_meaning}.
 * {@code kanji.jlpt} is left {@code NULL}; {@link JlptImporter} fills it afterwards.
 */
@Component
public class KanjidicImporter {

    private static final Logger log = LoggerFactory.getLogger(KanjidicImporter.class);

    static final String FILE_NAME = "kanjidic2.xml.gz";

    private static final Set<String> MEANING_LANGUAGES = Set.of("en", "es", "fr", "pt");
    private static final String DEFAULT_MEANING_LANG = "en";

    private static final String TRUNCATE =
            "TRUNCATE TABLE kanji, kanji_meaning, kanji_reading RESTART IDENTITY CASCADE";
    private static final String INSERT_KANJI =
            "INSERT INTO kanji (literal, stroke_count, grade, jlpt, frequency, radical_number) VALUES (?, ?, ?, NULL, ?, ?)";
    private static final String INSERT_READING =
            "INSERT INTO kanji_reading (kanji_literal, type, position, value) VALUES (?, ?, ?, ?)";
    private static final String INSERT_MEANING =
            "INSERT INTO kanji_meaning (kanji_literal, lang, position, text) VALUES (?, ?, ?, ?)";

    private final JdbcTemplate jdbc;
    private final AppProperties properties;

    public KanjidicImporter(JdbcTemplate jdbc, AppProperties properties) {
        this.jdbc = jdbc;
        this.properties = properties;
    }

    @Transactional
    public long importData() {
        return importData(properties.dataDir());
    }

    /**
     * @param dataDir directory that contains {@code kanjidic2.xml.gz}
     * @return the number of kanji imported
     */
    @Transactional
    public long importData(Path dataDir) {
        Path file = ImportSupport.requireFile(dataDir.resolve(FILE_NAME));
        log.info("Importing KANJIDIC2 from {}", file.toAbsolutePath());

        jdbc.execute(TRUNCATE);

        XMLInputFactory factory = ImportSupport.newXmlInputFactory();
        Chunk chunk = new Chunk();
        long kanji = 0;
        try (InputStream in = new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file), 1 << 16), 1 << 16)) {
            XMLStreamReader reader = factory.createXMLStreamReader(in);
            try {
                while (reader.hasNext()) {
                    if (reader.next() == START_ELEMENT && "character".equals(reader.getLocalName())) {
                        if (readCharacter(reader, chunk)) {
                            kanji++;
                        }
                        if (chunk.kanji.size() >= ImportSupport.BATCH_SIZE) {
                            chunk.flush(jdbc);
                        }
                    }
                }
            } finally {
                reader.close();
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read " + file, e);
        } catch (XMLStreamException e) {
            throw new IllegalStateException("Failed to parse " + file, e);
        }
        chunk.flush(jdbc);

        log.info("KANJIDIC2 import finished: {} kanji", kanji);
        return kanji;
    }

    /** @return {@code true} if the character was complete and has been buffered */
    private boolean readCharacter(XMLStreamReader reader, Chunk chunk) throws XMLStreamException {
        String literal = null;
        Short strokeCount = null;
        Short grade = null;
        Integer frequency = null;
        Short radicalNumber = null;
        short onPosition = 0;
        short kunPosition = 0;
        Map<String, Short> meaningPositions = new HashMap<>();
        List<Object[]> readings = new ArrayList<>();
        List<Object[]> meanings = new ArrayList<>();

        while (reader.hasNext()) {
            int event = reader.next();
            if (event == END_ELEMENT && "character".equals(reader.getLocalName())) {
                break;
            }
            if (event != START_ELEMENT) {
                continue;
            }
            switch (reader.getLocalName()) {
                case "literal" -> literal = reader.getElementText().trim();
                // Only the first <stroke_count> is the accepted count; later ones are common miscounts.
                case "stroke_count" -> {
                    short value = Short.parseShort(reader.getElementText().trim());
                    if (strokeCount == null) {
                        strokeCount = value;
                    }
                }
                case "grade" -> grade = Short.parseShort(reader.getElementText().trim());
                case "freq" -> frequency = Integer.parseInt(reader.getElementText().trim());
                case "rad_value" -> {
                    if ("classical".equals(reader.getAttributeValue(null, "rad_type"))) {
                        radicalNumber = Short.parseShort(reader.getElementText().trim());
                    }
                }
                case "reading" -> {
                    String type = reader.getAttributeValue(null, "r_type");
                    if ("ja_on".equals(type)) {
                        readings.add(new Object[]{"on", onPosition++, reader.getElementText().trim()});
                    } else if ("ja_kun".equals(type)) {
                        readings.add(new Object[]{"kun", kunPosition++, reader.getElementText().trim()});
                    }
                }
                case "meaning" -> {
                    String lang = reader.getAttributeValue(null, "m_lang");
                    if (lang == null || lang.isBlank()) {
                        lang = DEFAULT_MEANING_LANG;
                    }
                    if (MEANING_LANGUAGES.contains(lang)) {
                        short position = meaningPositions.getOrDefault(lang, (short) 0);
                        meaningPositions.put(lang, (short) (position + 1));
                        meanings.add(new Object[]{lang, position, reader.getElementText().trim()});
                    }
                }
                default -> {
                }
            }
        }

        if (literal == null || strokeCount == null || radicalNumber == null) {
            log.warn("Skipping incomplete KANJIDIC2 character (literal={}, stroke_count={}, classical radical={})",
                    literal, strokeCount, radicalNumber);
            return false;
        }

        chunk.kanji.add(new Object[]{literal, strokeCount, grade, frequency, radicalNumber});
        for (Object[] reading : readings) {
            chunk.readings.add(new Object[]{literal, reading[0], reading[1], reading[2]});
        }
        for (Object[] meaning : meanings) {
            chunk.meanings.add(new Object[]{literal, meaning[0], meaning[1], meaning[2]});
        }
        return true;
    }

    /** Rows buffered for up to {@link ImportSupport#BATCH_SIZE} kanji; parents are flushed first. */
    private static final class Chunk {
        final List<Object[]> kanji = new ArrayList<>();
        final List<Object[]> readings = new ArrayList<>();
        final List<Object[]> meanings = new ArrayList<>();

        void flush(JdbcTemplate jdbc) {
            ImportSupport.batch(jdbc, INSERT_KANJI, kanji);
            ImportSupport.batch(jdbc, INSERT_READING, readings);
            ImportSupport.batch(jdbc, INSERT_MEANING, meanings);
        }
    }
}
