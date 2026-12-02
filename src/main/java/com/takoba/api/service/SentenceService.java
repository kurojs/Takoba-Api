package com.takoba.api.service;

import com.takoba.api.config.AppProperties;
import com.takoba.api.dto.request.SentenceSearchRequest;
import com.takoba.api.dto.response.SentenceDto;
import com.takoba.api.model.Sentence;
import com.takoba.api.model.SentenceLink;
import com.takoba.api.repository.SentenceRepository;
import com.takoba.api.service.text.QueryNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class SentenceService {

    private final SentenceRepository sentenceRepository;
    private final AppProperties appProperties;

    @Transactional(readOnly = true)
    public List<SentenceDto> searchSentences(SentenceSearchRequest req) {
        String normalized = QueryNormalizer.normalize(req.query());
        if (normalized.isEmpty()) {
            return List.of();
        }

        int limit = appProperties.limits().sentences();
        String pattern = "%" + QueryNormalizer.escapeLike(normalized) + "%";

        List<Sentence> candidates = sentenceRepository.findJapaneseContaining(pattern, limit * 4);
        if (candidates.isEmpty()) {
            return List.of();
        }

        List<Long> sentenceIds = candidates.stream().map(Sentence::getId).toList();
        String targetLang = req.language().getTatoebaCode();
        Set<String> langs = Set.of(targetLang, "eng");

        List<SentenceLink> links = sentenceRepository.findLinks(sentenceIds, langs);
        Map<Long, Map<String, String>> translationsBySentence = new HashMap<>();
        for (SentenceLink link : links) {
            long sentenceId = link.getSentence().getId();
            String lang = link.getTranslation().getLang();
            String text = link.getTranslation().getText();
            translationsBySentence
                    .computeIfAbsent(sentenceId, _ -> new HashMap<>())
                    .putIfAbsent(lang, text);
        }

        return candidates.stream()
                .map(sentence -> toSentenceDto(sentence, translationsBySentence.get(sentence.getId()), targetLang))
                .filter(Objects::nonNull)
                .limit(limit)
                .toList();
    }

    private SentenceDto toSentenceDto(Sentence sentence, Map<String, String> byLang, String targetLang) {
        if (byLang == null) {
            return null;
        }
        String targetText = byLang.get(targetLang);
        String engText = byLang.get("eng");
        if (targetText == null && engText == null) {
            return null;
        }
        String translation = targetText != null ? targetText : engText;
        return new SentenceDto(sentence.getText(), translation, engText);
    }
}
