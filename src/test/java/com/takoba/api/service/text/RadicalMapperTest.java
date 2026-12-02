package com.takoba.api.service.text;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RadicalMapperTest {

    @Test
    void toChar_mapsValidKangxiNumbersToNormalizedIdeographs() {
        assertThat(RadicalMapper.toChar(1)).isEqualTo("一");
        assertThat(RadicalMapper.toChar(85)).isEqualTo("水");
        assertThat(RadicalMapper.toChar(214)).isEqualTo("龠");
    }

    @Test
    void toChar_throwsWhenOutOfRange() {
        assertThatThrownBy(() -> RadicalMapper.toChar(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RadicalMapper.toChar(215))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
