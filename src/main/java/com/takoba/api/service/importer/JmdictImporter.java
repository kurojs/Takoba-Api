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
import java.util.List;
import java.util.Set;
import java.util.zip.GZIPInputStream;

import static javax.xml.stream.XMLStreamConstants.END_ELEMENT;
import static javax.xml.stream.XMLStreamConstants.START_ELEMENT;

/**
 * Imports {@code JMdict.gz} into {@code entry}, {@code entry_kanji}, {@code entry_kana},
 * {@code sense} and {@code gloss}.
 */
@Component
public class JmdictImporter {

    private static final Logger log = LoggerFactory.getLogger(JmdictImporter.class);

    static final String FILE_NAME = "JMdict.gz";

    private static final String XML_NAMESPACE = "http://www.w3.org/XML/1998/namespace";
    private static final String DEFAULT_GLOSS_LANG = "eng";
    private static final Set<String> COMMON_PRIORITIES = Set.of("ichi1", "news1", "spec1", "spec2", "gai1");

    private static final String TRUNCATE =
            "TRUNCATE TABLE entry, entry_kanji, entry_kana, sense, gloss RESTART IDENTITY CASCADE";
    private static final String INSERT_ENTRY =
            "INSERT INTO entry (id, is_common) VALUES (?, ?)";
    private static final String INSERT_KANJI =
            "INSERT INTO entry_kanji (entry_id, position, text, is_common) VALUES (?, ?, ?, ?)";
    private static final String INSERT_KANA =
            "INSERT INTO entry_kana (entry_id, position, text, is_common) VALUES (?, ?, ?, ?)";
    private static final String INSERT_SENSE =
            "INSERT INTO sense (id, entry_id, position, pos) VALUES (?, ?, ?, ?)";
    private static final String INSERT_GLOSS =
            "INSERT INTO gloss (sense_id, position, lang, text) VALUES (?, ?, ?, ?)";

    private final JdbcTemplate jdbc;
    private final AppProperties properties;

    public JmdictImporter(JdbcTemplate jdbc, AppProperties properties) {
        this.jdbc = jdbc;
        this.properties = properties;
    }

    @Transactional
    public long importData() {
        return importData(properties.dataDir());
    }

    /**
     * @param dataDir directory that contains {@code JMdict.gz}
     * @return the number of entries imported
     */
    @Transactional
    public long importData(Path dataDir) {
        Path file = ImportSupport.requireFile(dataDir.resolve(FILE_NAME));
        log.info("Importing JMdict from {}", file.toAbsolutePath());

        jdbc.execute(TRUNCATE);

        // JMdict references an entity (&n;, &v1;, ...) in almost every <pos>; the JAXP defaults
        // would abort the parse long before the end of the file. Must be set before the factory exists.
        System.setProperty("jdk.xml.entityExpansionLimit", "0");
        System.setProperty("jdk.xml.totalEntitySizeLimit", "0");
        System.setProperty("jdk.xml.entityReplacementLimit", "0");
        XMLInputFactory factory = ImportSupport.newXmlInputFactory();

        Chunk chunk = new Chunk();
        long entries = 0;
        try (InputStream in = new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file), 1 << 16), 1 << 16)) {
            XMLStreamReader reader = factory.createXMLStreamReader(in);
            try {
                while (reader.hasNext()) {
                    if (reader.next() == START_ELEMENT && "entry".equals(reader.getLocalName())) {
                        readEntry(reader, chunk);
                        entries++;
                        if (chunk.entries.size() >= ImportSupport.BATCH_SIZE) {
                            chunk.flush(jdbc);
                        }
                        if (entries % 50_000 == 0) {
                            log.info("JMdict: {} entries processed", entries);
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
        syncSenseSequence(chunk.nextSenseId - 1);

        log.info("JMdict import finished: {} entries", entries);
        return entries;
    }

    private void readEntry(XMLStreamReader reader, Chunk chunk) throws XMLStreamException {
        long entryId = -1;
        boolean entryCommon = false;
        short kanjiPosition = 0;
        short kanaPosition = 0;
        short sensePosition = 0;
        String previousPos = null;

        while (reader.hasNext()) {
            int event = reader.next();
            if (event == END_ELEMENT && "entry".equals(reader.getLocalName())) {
                break;
            }
            if (event != START_ELEMENT) {
                continue;
            }
            switch (reader.getLocalName()) {
                case "ent_seq" -> entryId = Long.parseLong(reader.getElementText().trim());
                case "k_ele" -> {
                    Form form = readForm(reader, "k_ele", "keb", "ke_pri");
                    chunk.kanji.add(new Object[]{entryId, kanjiPosition++, form.text(), form.common()});
                    entryCommon |= form.common();
                }
                case "r_ele" -> {
                    Form form = readForm(reader, "r_ele", "reb", "re_pri");
                    chunk.kana.add(new Object[]{entryId, kanaPosition++, form.text(), form.common()});
                    entryCommon |= form.common();
                }
                case "sense" -> {
                    long senseId = chunk.nextSenseId++;
                    List<String> posValues = new ArrayList<>();
                    short glossPosition = 0;
                    while (reader.hasNext()) {
                        int senseEvent = reader.next();
                        if (senseEvent == END_ELEMENT && "sense".equals(reader.getLocalName())) {
                            break;
                        }
                        if (senseEvent != START_ELEMENT) {
                            continue;
                        }
                        switch (reader.getLocalName()) {
                            case "pos" -> posValues.add(reader.getElementText().trim());
                            case "gloss" -> {
                                String lang = glossLanguage(reader);
                                String text = reader.getElementText();
                                chunk.glosses.add(new Object[]{senseId, glossPosition++, lang, text});
                            }
                            default -> {
                            }
                        }
                    }
                    // A sense without <pos> inherits the pos of the previous sense of the same entry.
                    String pos = posValues.isEmpty() ? previousPos : String.join("; ", posValues);
                    previousPos = pos;
                    chunk.senses.add(new Object[]{senseId, entryId, sensePosition++, pos});
                }
                default -> {
                }
            }
        }

        if (entryId < 0) {
            throw new IllegalStateException("Found a JMdict <entry> without <ent_seq>");
        }
        chunk.entries.add(new Object[]{entryId, entryCommon});
    }

    /** Reads a {@code <k_ele>} / {@code <r_ele>} and reports whether any of its priorities is "common". */
    private Form readForm(XMLStreamReader reader, String container, String textElement, String priorityElement)
            throws XMLStreamException {
        String text = null;
        boolean common = false;
        while (reader.hasNext()) {
            int event = reader.next();
            if (event == END_ELEMENT && container.equals(reader.getLocalName())) {
                break;
            }
            if (event != START_ELEMENT) {
                continue;
            }
            String name = reader.getLocalName();
            if (name.equals(textElement)) {
                text = reader.getElementText();
            } else if (name.equals(priorityElement)) {
                common |= COMMON_PRIORITIES.contains(reader.getElementText().trim());
            }
        }
        if (text == null) {
            throw new IllegalStateException("Found a JMdict <" + container + "> without <" + textElement + ">");
        }
        return new Form(text, common);
    }

    private String glossLanguage(XMLStreamReader reader) {
        String lang = reader.getAttributeValue(XML_NAMESPACE, "lang");
        if (lang == null) {
            lang = reader.getAttributeValue(null, "xml:lang");
        }
        if (lang == null) {
            lang = reader.getAttributeValue(null, "lang");
        }
        return (lang == null || lang.isBlank()) ? DEFAULT_GLOSS_LANG : lang.trim();
    }

    /**
     * Sense ids are assigned explicitly (so glosses can reference them inside the same batch),
     * so the identity sequence has to be moved past them for any later default-id insert.
     */
    private void syncSenseSequence(long lastSenseId) {
        jdbc.queryForObject("SELECT setval(pg_get_serial_sequence('sense', 'id'), ?, ?)", Long.class,
                Math.max(lastSenseId, 1L), lastSenseId > 0);
    }

    private record Form(String text, boolean common) {
    }

    /** Rows buffered for up to {@link ImportSupport#BATCH_SIZE} entries; flushed parents first. */
    private static final class Chunk {
        final List<Object[]> entries = new ArrayList<>();
        final List<Object[]> kanji = new ArrayList<>();
        final List<Object[]> kana = new ArrayList<>();
        final List<Object[]> senses = new ArrayList<>();
        final List<Object[]> glosses = new ArrayList<>();
        long nextSenseId = 1;

        void flush(JdbcTemplate jdbc) {
            ImportSupport.batch(jdbc, INSERT_ENTRY, entries);
            ImportSupport.batch(jdbc, INSERT_KANJI, kanji);
            ImportSupport.batch(jdbc, INSERT_KANA, kana);
            ImportSupport.batch(jdbc, INSERT_SENSE, senses);
            ImportSupport.batch(jdbc, INSERT_GLOSS, glosses);
        }
    }
}
