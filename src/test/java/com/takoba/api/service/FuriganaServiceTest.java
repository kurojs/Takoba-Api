package com.takoba.api.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FuriganaServiceTest {

    private FuriganaService furiganaService;

    @BeforeEach
    void setUp() {
        KuromojiTokenizer tokenizer = new KuromojiTokenizer();
        tokenizer.init();
        furiganaService = new FuriganaService(tokenizer);
    }

    @Test
    void toFurigana_formatsOkuriganaExamples() {
        assertThat(furiganaService.toFurigana("食べる")).isEqualTo("食(た)べる");
        assertThat(furiganaService.toFurigana("お願い")).isEqualTo("お願(ねが)い");
        assertThat(furiganaService.toFurigana("感じ取れた")).isEqualTo("感(かん)じ取(と)れた");
    }

    @Test
    void toFurigana_returnsNullWhenNoKanji() {
        assertThat(furiganaService.toFurigana("ひらがなとカタカナ")).isNull();
    }
}
