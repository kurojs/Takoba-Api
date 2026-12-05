package com.takoba.api.service.text;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MoraSplitterTest {

    @Test
    void split_givesOneMoraPerKana() {
        assertThat(MoraSplitter.split("たべる")).containsExactly("た", "べ", "る");
    }

    @Test
    void split_attachesSmallKanaToThePreviousMora() {
        assertThat(MoraSplitter.split("きゃく")).containsExactly("きゃ", "く");
        assertThat(MoraSplitter.split("しゅくだい")).containsExactly("しゅ", "く", "だ", "い");
        assertThat(MoraSplitter.split("ファイル")).containsExactly("ファ", "イ", "ル");
    }

    @Test
    void split_countsSokuonHatsuonAndLongVowelMarkAsTheirOwnMora() {
        assertThat(MoraSplitter.split("がっこう")).containsExactly("が", "っ", "こ", "う");
        assertThat(MoraSplitter.split("ほん")).containsExactly("ほ", "ん");
        assertThat(MoraSplitter.split("ラーメン")).containsExactly("ラ", "ー", "メ", "ン");
    }

    @Test
    void split_keepsALeadingSmallKanaAsItsOwnMora() {
        assertThat(MoraSplitter.split("ゃ")).containsExactly("ゃ");
    }

    @Test
    void split_returnsEmptyListForNullOrEmpty() {
        assertThat(MoraSplitter.split(null)).isEmpty();
        assertThat(MoraSplitter.split("")).isEmpty();
    }
}
