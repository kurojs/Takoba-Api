package com.takoba.api.dto;

import com.takoba.api.dto.request.*;
import com.takoba.api.model.Language;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class RequestValidationTest {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    void wordSearchRequest_validatesQueryAndLanguage() {
        assertThat(validator.validate(new WordSearchRequest("食べる", Language.SPANISH, false))).isEmpty();
        assertInvalidField(new WordSearchRequest(" ", Language.SPANISH, false), "query");
        assertInvalidField(new WordSearchRequest("a".repeat(201), Language.SPANISH, false), "query");
        assertInvalidField(new WordSearchRequest("食べる", null, false), "language");
    }

    @Test
    void kanjiSearchRequest_validatesQueryAndLanguage() {
        assertThat(validator.validate(new KanjiSearchRequest("水", Language.ENGLISH))).isEmpty();
        assertInvalidField(new KanjiSearchRequest("", Language.ENGLISH), "query");
        assertInvalidField(new KanjiSearchRequest("a".repeat(201), Language.ENGLISH), "query");
        assertInvalidField(new KanjiSearchRequest("水", null), "language");
    }

    @Test
    void sentenceSearchRequest_validatesQueryMax100AndLanguage() {
        assertThat(validator.validate(new SentenceSearchRequest("猫", Language.SPANISH, true))).isEmpty();
        assertInvalidField(new SentenceSearchRequest("", Language.SPANISH, false), "query");
        assertInvalidField(new SentenceSearchRequest("a".repeat(101), Language.SPANISH, false), "query");
        assertInvalidField(new SentenceSearchRequest("猫", null, false), "language");
    }

    @Test
    void furiganaRequest_validatesTextMax2000() {
        assertThat(validator.validate(new FuriganaRequest("漢字"))).isEmpty();
        assertInvalidField(new FuriganaRequest(" "), "text");
        assertInvalidField(new FuriganaRequest("a".repeat(2001)), "text");
    }

    @Test
    void translateRequest_validatesTextSourceAndTarget() {
        assertThat(validator.validate(new TranslateRequest("こんにちは", "auto", "es"))).isEmpty();
        assertThat(validator.validate(new TranslateRequest("hello", "en", "zh-CN"))).isEmpty();
        assertInvalidField(new TranslateRequest("", "auto", "es"), "text");
        assertInvalidField(new TranslateRequest("a".repeat(5001), "auto", "es"), "text");
        assertInvalidField(new TranslateRequest("hi", "INVALID", "es"), "source");
        assertInvalidField(new TranslateRequest("hi", "auto", "auto"), "target");
    }

    @Test
    void aiExplainRequest_validatesQueryModelLanguageAndCustomPrompt() {
        assertThat(validator.validate(new AiExplainRequest("食べる", "gemini-2.5-flash", "Spanish", null))).isEmpty();
        assertInvalidField(new AiExplainRequest("", "gemini-2.5-flash", "Spanish", null), "query");
        assertInvalidField(new AiExplainRequest("a".repeat(2001), "gemini-2.5-flash", "Spanish", null), "query");
        assertInvalidField(new AiExplainRequest("食べる", "bad/model?name", "Spanish", null), "model");
        assertInvalidField(new AiExplainRequest("食べる", "gemini-2.5-flash", "", null), "language");
        assertInvalidField(new AiExplainRequest("食べる", "gemini-2.5-flash", "Spanish", "a".repeat(4001)), "customPrompt");
    }

    private <T> void assertInvalidField(T dto, String expectedField) {
        Set<ConstraintViolation<T>> violations = validator.validate(dto);
        assertThat(violations)
                .extracting(v -> v.getPropertyPath().toString())
                .contains(expectedField);
    }
}
