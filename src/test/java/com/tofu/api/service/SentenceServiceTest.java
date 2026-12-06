package com.tofu.api.service;

import com.tofu.api.config.AppProperties;
import com.tofu.api.dto.request.SentenceSearchRequest;
import com.tofu.api.dto.response.SentenceDto;
import com.tofu.api.model.Language;
import com.tofu.api.model.Sentence;
import com.tofu.api.model.SentenceLink;
import com.tofu.api.repository.SentenceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SentenceServiceTest {

    @Mock
    private SentenceRepository sentenceRepository;

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private AppProperties appProperties;

    @InjectMocks
    private SentenceService sentenceService;

    @BeforeEach
    void setUp() {
        when(appProperties.limits().sentences()).thenReturn(5);
    }

    @Test
    void searchSentences_fallsBackToEnglishAndFiltersUntranslated() {
        Sentence s1 = new Sentence(1L, "jpn", "水を飲む。");
        Sentence s2 = new Sentence(2L, "jpn", "水が好きだ。");
        Sentence s3 = new Sentence(3L, "jpn", "冷たい水。");

        Sentence t1Spa = new Sentence(10L, "spa", "Bebo agua.");
        Sentence t1Eng = new Sentence(11L, "eng", "I drink water.");
        Sentence t2Eng = new Sentence(12L, "eng", "I like water.");

        when(sentenceRepository.findJapaneseContaining("%水%", 20)).thenReturn(List.of(s1, s2, s3));
        when(sentenceRepository.findLinks(List.of(1L, 2L, 3L), Set.of("spa", "eng"))).thenReturn(List.of(
                link(s1, t1Spa),
                link(s1, t1Eng),
                link(s2, t2Eng)
        ));

        List<SentenceDto> results = sentenceService.searchSentences(new SentenceSearchRequest("水", Language.SPANISH, false));

        assertThat(results).containsExactly(
                new SentenceDto("水を飲む。", "Bebo agua.", "I drink water."),
                new SentenceDto("水が好きだ。", "I like water.", "I like water.")
        );
    }

    @Test
    void searchSentences_englishTargetDoesNotThrowOnDuplicateEng() {
        Sentence s1 = new Sentence(1L, "jpn", "水を飲む。");
        Sentence t1Eng = new Sentence(11L, "eng", "I drink water.");

        when(sentenceRepository.findJapaneseContaining("%水%", 20)).thenReturn(List.of(s1));
        when(sentenceRepository.findLinks(List.of(1L), Set.of("eng"))).thenReturn(List.of(link(s1, t1Eng)));

        List<SentenceDto> results =
                sentenceService.searchSentences(new SentenceSearchRequest("水", Language.ENGLISH, false));

        assertThat(results).containsExactly(
                new SentenceDto("水を飲む。", "I drink water.", "I drink water.")
        );
    }

    private SentenceLink link(Sentence sentence, Sentence translation) {
        SentenceLink sl = new SentenceLink();
        sl.setSentence(sentence);
        sl.setTranslation(translation);
        return sl;
    }
}
