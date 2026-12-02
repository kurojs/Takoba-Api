package com.takoba.api.service;

import com.takoba.api.config.AppProperties;
import com.takoba.api.dto.request.WordSearchRequest;
import com.takoba.api.dto.response.WordDto;
import com.takoba.api.model.*;
import com.takoba.api.repository.EntryRepository;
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
class WordServiceTest {

    @Mock
    private EntryRepository entryRepository;

    @Mock
    private KuromojiTokenizer kuromojiTokenizer;

    @Mock
    private PitchService pitchService;

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private AppProperties appProperties;

    @InjectMocks
    private WordService wordService;

    @BeforeEach
    void setUp() {
        when(appProperties.limits().words()).thenReturn(20);
    }

    @Test
    void searchWords_fallsBackToKuromojiBaseFormWhenConjugatedJapaneseHasNoDirectMatch() {
        when(entryRepository.findIdsByFormExact("食べた", 20)).thenReturn(List.of());
        when(entryRepository.findIdsByFormPrefix("食べた%", 20)).thenReturn(List.of());
        when(entryRepository.findIdsByFormContains("%食べた%", 20)).thenReturn(List.of());

        when(kuromojiTokenizer.tokens("食べた")).thenReturn(List.of(
                new KuromojiTokenizer.Token("食べ", "食べる", "たべ", "動詞"),
                new KuromojiTokenizer.Token("た", "た", "た", "助動詞")
        ));

        when(entryRepository.findIdsByFormExact("食べる", 20)).thenReturn(List.of(100L));
        when(entryRepository.findIdsByFormPrefix("食べる%", 20)).thenReturn(List.of());
        when(entryRepository.findIdsByFormContains("%食べる%", 20)).thenReturn(List.of());

        Entry entry = new Entry();
        entry.setId(100L);
        entry.setCommon(true);
        entry.setKanjiForms(List.of(new EntryKanji(null, entry, "食べる", true, (short) 0)));
        entry.setKanaForms(List.of(new EntryKana(null, entry, "たべる", true, (short) 0)));
        Sense sense = new Sense();
        sense.setEntry(entry);
        sense.setPosition((short) 0);
        sense.setPos("Ichidan verb");
        sense.setGlosses(List.of(
                new Gloss(null, sense, "eng", "to eat", (short) 0),
                new Gloss(null, sense, "spa", "comer", (short) 0)
        ));
        entry.setSenses(List.of(sense));

        when(entryRepository.findAllById(java.util.Set.of(100L))).thenReturn(List.of(entry));
        when(pitchService.pitchFor("食べる", "たべる")).thenReturn(null);

        List<WordDto> words = wordService.searchWords(new WordSearchRequest("食べた", Language.SPANISH, false));

        assertThat(words).hasSize(1);
        assertThat(words.get(0).reading().kanji()).isEqualTo("食べる");
        assertThat(words.get(0).reading().kana()).isEqualTo("たべる");
        assertThat(words.get(0).senses()).hasSize(2);
        assertThat(words.get(0).senses().get(0).language()).isEqualTo("Spanish");
        assertThat(words.get(0).senses().get(1).language()).isEqualTo("English");
    }
}
