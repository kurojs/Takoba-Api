package com.takoba.api;

import com.takoba.api.config.AppProperties;

import java.nio.file.Path;
import java.time.Duration;

/**
 * Builds {@link AppProperties} for unit tests that do not start Spring.
 */
public final class TestAppProperties {

    private TestAppProperties() {
    }

    public static AppProperties defaults() {
        return build(60, "test-key");
    }

    public static AppProperties withRateLimit(int perMinute) {
        return build(perMinute, "test-key");
    }

    public static AppProperties withGoogleKey(String googleTranslateKey) {
        return build(60, googleTranslateKey);
    }

    private static AppProperties build(int perMinute, String googleTranslateKey) {
        return new AppProperties(
                Path.of("./data"),
                new AppProperties.RateLimit(perMinute),
                new AppProperties.Http(Duration.ofSeconds(5)),
                new AppProperties.Cache(Duration.ofHours(24), 100, 100),
                new AppProperties.Limits(20, 10, 5),
                googleTranslateKey
        );
    }
}
