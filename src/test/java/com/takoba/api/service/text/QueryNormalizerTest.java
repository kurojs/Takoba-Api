package com.takoba.api.service.text;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class QueryNormalizerTest {

    @Test
    void normalize_trimsAndAppliesNfkc() {
        assertThat(QueryNormalizer.normalize("  ｶﾀｶﾅ ＡＢＣ  ")).isEqualTo("カタカナ ABC");
        assertThat(QueryNormalizer.normalize(null)).isEmpty();
    }

    @Test
    void isJapanese_detectsKanaAndKanji() {
        assertThat(QueryNormalizer.isJapanese("食べる")).isTrue();
        assertThat(QueryNormalizer.isJapanese("カタカナ")).isTrue();
        assertThat(QueryNormalizer.isJapanese("comer")).isFalse();
        assertThat(QueryNormalizer.isJapanese("")).isFalse();
    }

    @Test
    void escapeLike_escapesWildcardsAndBackslash() {
        assertThat(QueryNormalizer.escapeLike("100%_a\\b")).isEqualTo("100\\%\\_a\\\\b");
    }
}
