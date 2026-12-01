package com.takoba.api.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

@Getter
public enum Language {

    ENGLISH("English", "eng", "en", "eng", "en"),
    SPANISH("Spanish", "spa", "es", "spa", "es"),
    GERMAN("German", "ger", null, "deu", "de"),
    FRENCH("French", "fre", "fr", "fra", "fr"),
    RUSSIAN("Russian", "rus", null, "rus", "ru"),
    DUTCH("Dutch", "dut", null, "nld", "nl"),
    SWEDISH("Swedish", "swe", null, "swe", "sv"),
    HUNGARIAN("Hungarian", "hun", null, "hun", "hu"),
    SLOVENIAN("Slovenian", "slv", null, "slv", "sl");

    private final String displayName;
    private final String jmdictCode;
    private final String kanjidicCode;
    private final String tatoebaCode;
    private final String googleCode;

    Language(String displayName, String jmdictCode, String kanjidicCode, String tatoebaCode, String googleCode) {
        this.displayName = displayName;
        this.jmdictCode = jmdictCode;
        this.kanjidicCode = kanjidicCode;
        this.tatoebaCode = tatoebaCode;
        this.googleCode = googleCode;
    }

    @JsonCreator
    public static Language fromDisplayName(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Language cannot be null or blank");
        }
        return Arrays.stream(values())
                .filter(lang -> lang.displayName.equalsIgnoreCase(value.trim()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown language: " + value));
    }

    @JsonValue
    public String getDisplayName() {
        return displayName;
    }
}
