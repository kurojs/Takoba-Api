package com.takoba.api.service;

import com.takoba.api.dto.response.PitchItemDto;
import com.takoba.api.model.PitchAccent;
import com.takoba.api.repository.PitchAccentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PitchServiceTest {

    @Mock
    private PitchAccentRepository pitchAccentRepository;

    @InjectMocks
    private PitchService pitchService;

    @Test
    void pitchFor_downstep0_heiban() {
        when(pitchAccentRepository.findFirstByWordAndReadingOrderByIdAsc("桜", "さくら"))
                .thenReturn(Optional.of(new PitchAccent(1L, "桜", "さくら", (short) 0)));

        List<PitchItemDto> result = pitchService.pitchFor("桜", "さくら");

        assertThat(result).containsExactly(
                new PitchItemDto("さ", false),
                new PitchItemDto("くら", true)
        );
    }

    @Test
    void pitchFor_downstep1_atamadaka() {
        when(pitchAccentRepository.findFirstByWordAndReadingOrderByIdAsc("雨", "あめ"))
                .thenReturn(Optional.of(new PitchAccent(2L, "雨", "あめ", (short) 1)));

        List<PitchItemDto> result = pitchService.pitchFor("雨", "あめ");

        assertThat(result).containsExactly(
                new PitchItemDto("あ", true),
                new PitchItemDto("め", false)
        );
    }

    @Test
    void pitchFor_downstep2_nakadaka_and_fallsBackToKana() {
        when(pitchAccentRepository.findFirstByWordAndReadingOrderByIdAsc("食べる", "たべる"))
                .thenReturn(Optional.empty());
        when(pitchAccentRepository.findFirstByWordAndReadingOrderByIdAsc("たべる", "たべる"))
                .thenReturn(Optional.of(new PitchAccent(3L, "たべる", "たべる", (short) 2)));

        List<PitchItemDto> result = pitchService.pitchFor("食べる", "たべる");

        assertThat(result).containsExactly(
                new PitchItemDto("た", false),
                new PitchItemDto("べ", true),
                new PitchItemDto("る", false)
        );
    }

    @Test
    void pitchFor_downstepGreaterThanMoras_returnsNull() {
        when(pitchAccentRepository.findFirstByWordAndReadingOrderByIdAsc("日", "ひ"))
                .thenReturn(Optional.of(new PitchAccent(4L, "日", "ひ", (short) 5)));

        assertThat(pitchService.pitchFor("日", "ひ")).isNull();
    }
}
