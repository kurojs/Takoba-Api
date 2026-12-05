package com.takoba.api.config;


import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.nio.file.Path;
import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "takoba")
public record AppProperties(
        @NotNull Path dataDir,
        @Valid @NotNull RateLimit rateLimit,
        @Valid @NotNull Http http,
        @Valid @NotNull Cache cache,
        @Valid @NotNull Limits limits,
        // Optional. Blank means: skip translate-pa and use only the keyless legacy endpoint.
        String googleTranslateKey
) {
    public record RateLimit(
            @Min(1) @Max(10000) int perMinute
    ) {
    }

    public record Http(
            @NotNull Duration timeout
    ) {
    }

    public record Cache(
            @NotNull Duration translationTtl,
            @Min(1) int translationMax,
            @Min(1) int audioMax
    ) {
    }

    public record Limits(
            @Min(1) @Max(100) int words,
            @Min(1) @Max(100) int kanji,
            @Min(1) @Max(100) int sentences

    ) {
    }

}
