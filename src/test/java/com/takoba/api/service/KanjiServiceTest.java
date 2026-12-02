package com.takoba.api.service;

import com.takoba.api.config.AppProperties;
import com.takoba.api.dto.request.KanjiSearchRequest;
import com.takoba.api.dto.response.KanjiDto;
import com.takoba.api.model.Kanji;
import com.takoba.api.model.KanjiMeaning;
import com.takoba.api.model.KanjiReading;
import com.takoba.api.model.Language;
import com.takoba.api.repository.KanjiRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KanjiServiceTest {

    @Mock
    private KanjiRepository kanjiRepository;

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private AppProperties appProperties;

    @InjectMocks
    private KanjiService kanjiService;

    @BeforeEach
    void setUp() {
        when(appProperties.limits().kanji()).thenReturn(10);
    }

    @Test
    void searchKanji_byLiterals_preservesInputOrderAndFallsBackToEnglishMeanings() {
        Kanji water = buildKanji("水", (short) 4, null, null, (short) 85, "water", "スイ", "みず");
        Kanji fire = buildKanji("火", (short) 4, (short) 1, (short) 5, (short) 86, "fire", "カ", "ひ");

        when(kanjiRepository.findAllById(List.of("火", "水"))).thenReturn(List.of(water, fire));

        List<KanjiDto> result = kanjiService.searchKanji(new KanjiSearchRequest("火水火", Language.SPANISH));

        assertThat(result).hasSize(2);
        assertThat(result.get(0).literal()).isEqualTo("火");
        assertThat(result.get(0).radical()).isEqualTo("火");
        assertThat(result.get(0).jlpt()).isEqualTo(5);
        assertThat(result.get(1).literal()).isEqualTo("水");
        assertThat(result.get(1).jlpt()).isZero();
        assertThat(result.get(1).grade()).isZero();
        assertThat(result.get(1).meanings()).containsExactly("water");
    }

    @Test
    void searchKanji_byMeaning_fallsBackToEnglishWhenRequestedLangEmpty() {
        Kanji water = buildKanji("水", (short) 4, (short) 1, (short) 5, (short) 85, "water", "スイ", "みず");
        when(kanjiRepository.findByMeaning("es", "%water%", 10)).thenReturn(List.of());
        when(kanjiRepository.findByMeaning("en", "%water%", 10)).thenReturn(List.of(water));

        List<KanjiDto> result = kanjiService.searchKanji(new KanjiSearchRequest("water", Language.SPANISH));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).literal()).isEqualTo("水");
    }

    private Kanji buildKanji(String literal, short strokes, Short grade, Short jlpt, short radical,
                             String enMeaning, String on, String kun) {
        Kanji k = new Kanji();
        k.setLiteral(literal);
        k.setStrokeCount(strokes);
        k.setGrade(grade);
        k.setJlpt(jlpt);
        k.setRadicalNumber(radical);
        k.setMeanings(List.of(new KanjiMeaning(null, k, "en", enMeaning, (short) 0)));
        k.setReadings(List.of(
                new KanjiReading(null, k, "on", on, (short) 0),
                new KanjiReading(null, k, "kun", kun, (short) 0)
        ));
        return k;
    }
}
