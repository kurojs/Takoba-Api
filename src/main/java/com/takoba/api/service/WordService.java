package com.takoba.api.service;

import com.takoba.api.config.AppProperties;
import com.takoba.api.dto.request.WordSearchRequest;
import com.takoba.api.dto.response.PitchItemDto;
import com.takoba.api.dto.response.ReadingDto;
import com.takoba.api.dto.response.SenseDto;
import com.takoba.api.dto.response.WordDto;
import com.takoba.api.model.*;
import com.takoba.api.repository.EntryRepository;
import com.takoba.api.service.text.QueryNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WordService {

    private static final Set<String> IGNORED_POS = Set.of("記号", "補助記号", "助詞", "助動詞");

    private final EntryRepository entryRepository;
    private final KuromojiTokenizer kuromojiTokenizer;
    private final PitchService pitchService;
    private final AppProperties appProperties;

    @Transactional(readOnly = true)
    public List<WordDto> searchWords(WordSearchRequest req) {
        String normalized = QueryNormalizer.normalize(req.query());
        if (normalized.isEmpty()) {
            return List.of();
        }

        int limit = appProperties.limits().words();
        Language language = req.language();
        Set<Long> orderedIds = QueryNormalizer.isJapanese(normalized)
                ? findJapaneseIds(normalized, limit)
                : findGlossIds(normalized, language.getJmdictCode(), limit);

        if (orderedIds.isEmpty()) {
            return List.of();
        }

        Map<Long, Entry> entriesById = entryRepository.findAllById(orderedIds).stream()
                .collect(Collectors.toMap(Entry::getId, Function.identity()));

        return orderedIds.stream()
                .map(entriesById::get)
                .filter(Objects::nonNull)
                .limit(limit)
                .map(entry -> toWordDto(entry, language))
                .toList();
    }

    private Set<Long> findJapaneseIds(String normalized, int limit) {
        Set<Long> orderedIds = new LinkedHashSet<>();
        collectJapaneseIds(normalized, limit, orderedIds);

        if (orderedIds.isEmpty()) {
            collectFromTokens(normalized, limit, orderedIds);
        }
        return orderedIds;
    }

    private void collectFromTokens(String normalized, int limit, Set<Long> orderedIds) {
        kuromojiTokenizer.tokens(normalized).stream()
                .filter(token -> !IGNORED_POS.contains(token.pos1()))
                .map(token -> QueryNormalizer.normalize(token.baseForm()))
                .filter(baseForm -> !baseForm.isEmpty() && !baseForm.equals(normalized))
                .takeWhile(_ -> orderedIds.size() < limit)
                .forEach(baseForm -> collectJapaneseIds(baseForm, limit - orderedIds.size(), orderedIds));
    }

    private Set<Long> findGlossIds(String normalized, String jmdictLang, int limit) {
        String pattern = "%" + QueryNormalizer.escapeLike(normalized) + "%";
        Set<Long> orderedIds = new LinkedHashSet<>(entryRepository.findIdsByGloss(jmdictLang, pattern, limit));
        if (orderedIds.isEmpty() && !"eng".equals(jmdictLang)) {
            orderedIds.addAll(entryRepository.findIdsByGloss("eng", pattern, limit));
        }
        return orderedIds;
    }

    private void collectJapaneseIds(String term, int limit, Set<Long> target) {
        if (limit <= 0) {
            return;
        }
        String escaped = QueryNormalizer.escapeLike(term);

        target.addAll(entryRepository.findIdsByFormExact(term, limit));
        if (target.size() >= limit) {
            return;
        }

        target.addAll(entryRepository.findIdsByFormPrefix(escaped + "%", limit));
        if (target.size() >= limit) {
            return;
        }

        target.addAll(entryRepository.findIdsByFormContains("%" + escaped + "%", limit));
    }

    private WordDto toWordDto(Entry entry, Language requestedLanguage) {
        String kana = entry.getKanaForms().stream()
                .min(Comparator.comparingInt(EntryKana::getPosition))
                .map(EntryKana::getText)
                .orElse("");

        String kanji = entry.getKanjiForms().stream()
                .min(Comparator.comparingInt(EntryKanji::getPosition))
                .map(EntryKanji::getText)
                .orElse(null);

        ReadingDto reading = new ReadingDto(kana, kanji);
        List<PitchItemDto> pitch = pitchService.pitchFor(kanji, kana);
        List<SenseDto> senses = buildSenses(entry, requestedLanguage);

        return new WordDto(reading, entry.isCommon(), pitch, senses);
    }

    private List<SenseDto> buildSenses(Entry entry, Language requestedLanguage) {
        List<Sense> sortedSenses = entry.getSenses().stream()
                .sorted(Comparator.comparingInt(Sense::getPosition))
                .toList();

        List<SenseDto> result = new ArrayList<>();
        String requestedCode = requestedLanguage.getJmdictCode();

        for (Sense sense : sortedSenses) {
            if (!"eng".equals(requestedCode)) {
                List<String> requestedGlosses = extractGlosses(sense, requestedCode);
                if (!requestedGlosses.isEmpty()) {
                    result.add(new SenseDto(requestedLanguage.getDisplayName(), sense.getPos(), requestedGlosses));
                }
            }

            List<String> englishGlosses = extractGlosses(sense, "eng");
            if (!englishGlosses.isEmpty()) {
                result.add(new SenseDto(Language.ENGLISH.getDisplayName(), sense.getPos(), englishGlosses));
            }
        }

        return result;
    }

    private List<String> extractGlosses(Sense sense, String jmdictLang) {
        return sense.getGlosses().stream()
                .filter(g -> jmdictLang.equals(g.getLang()))
                .sorted(Comparator.comparingInt(Gloss::getPosition))
                .map(Gloss::getText)
                .toList();
    }
}
