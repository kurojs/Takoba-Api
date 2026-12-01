package com.takoba.api.service.importer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.function.LongSupplier;

/**
 * Runs every importer, in dependency order, when the application starts with the {@code import} profile:
 * {@code ./mvnw spring-boot:run -Dspring-boot.run.profiles=import}
 */
@Component
@Profile("import")
public class ImportRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(ImportRunner.class);

    private final JmdictImporter jmdictImporter;
    private final KanjidicImporter kanjidicImporter;
    private final JlptImporter jlptImporter;
    private final KanjiumImporter kanjiumImporter;
    private final TatoebaImporter tatoebaImporter;

    public ImportRunner(JmdictImporter jmdictImporter,
                        KanjidicImporter kanjidicImporter,
                        JlptImporter jlptImporter,
                        KanjiumImporter kanjiumImporter,
                        TatoebaImporter tatoebaImporter) {
        this.jmdictImporter = jmdictImporter;
        this.kanjidicImporter = kanjidicImporter;
        this.jlptImporter = jlptImporter;
        this.kanjiumImporter = kanjiumImporter;
        this.tatoebaImporter = tatoebaImporter;
    }

    @Override
    public void run(String... args) {
        Instant start = Instant.now();

        timed("JMdict", jmdictImporter::importData);
        timed("KANJIDIC2", kanjidicImporter::importData);
        timed("JLPT", jlptImporter::importData);
        timed("Kanjium", kanjiumImporter::importData);
        timed("Tatoeba", tatoebaImporter::importData);

        log.info("All imports finished in {}", format(Duration.between(start, Instant.now())));
    }

    private void timed(String name, LongSupplier importer) {
        Instant start = Instant.now();
        long count = importer.getAsLong();
        log.info("{} done: {} rows in {}", name, count, format(Duration.between(start, Instant.now())));
    }

    private static String format(Duration duration) {
        return "%dm %02ds".formatted(duration.toMinutes(), duration.toSecondsPart());
    }
}
