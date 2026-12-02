package com.takoba.api.controller;

import com.takoba.api.dto.request.KanjiSearchRequest;
import com.takoba.api.dto.request.SentenceSearchRequest;
import com.takoba.api.dto.request.WordSearchRequest;
import com.takoba.api.dto.response.*;
import com.takoba.api.service.KanjiService;
import com.takoba.api.service.SentenceService;
import com.takoba.api.service.WordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class SearchController {

    private final WordService wordService;
    private final KanjiService kanjiService;
    private final SentenceService sentenceService;

    @PostMapping("/search/words")
    public WordsResponse words(@Valid @RequestBody WordSearchRequest wordSearchRequest) {
        List<WordDto> words = wordService.searchWords(wordSearchRequest);
        return new WordsResponse(words);
    }

    @PostMapping("/search/kanji")
    public KanjiResponse kanji(@Valid @RequestBody KanjiSearchRequest kanjiSearchRequest) {
        List<KanjiDto> kanji = kanjiService.searchKanji(kanjiSearchRequest);
        return new KanjiResponse(kanji);
    }

    @PostMapping("/search/sentences")
    public SentencesResponse sentences(@Valid @RequestBody SentenceSearchRequest sentenceSearchRequest) {
        List<SentenceDto> sentences = sentenceService.searchSentences(sentenceSearchRequest);
        return new SentencesResponse(sentences);
    }

}
