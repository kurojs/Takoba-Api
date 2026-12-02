package com.takoba.api.service;

import com.takoba.api.config.AppProperties;
import com.takoba.api.dto.request.KanjiSearchRequest;
import com.takoba.api.dto.response.KanjiDto;
import com.takoba.api.model.Kanji;
import com.takoba.api.model.KanjiMeaning;
import com.takoba.api.model.KanjiReading;
import com.takoba.api.repository.KanjiRepository;
import com.takoba.api.service.text.QueryNormalizer;
import com.takoba.api.service.text.RadicalMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class KanjiService {

    private final KanjiRepository kanjiRepository;
    private final AppProperties appProperties;

    @Transactional(readOnly = true)
    public List<KanjiDto> searchKanji(KanjiSearchRequest req) {
        String normalized = QueryNormalizer.normalize(req.query());
        if (normalized.isEmpty()) {
            return List.of();
        }

        int limit = appProperties.limits().kanji();
        String langCode = req.language().getKanjidicCode();

        List<String> kanjiLiterals = normalized.codePoints()
                .filter(cp -> Character.UnicodeScript.of(cp) == Character.UnicodeScript.HAN)
                .mapToObj(Character::toString)
                .distinct()
                .limit(limit)
                .toList();

        List<Kanji> results;
        if (!kanjiLiterals.isEmpty()) {
            Map<String, Kanji> foundByLiteral = kanjiRepository.findAllById(kanjiLiterals).stream()
                    .collect(Collectors.toMap(Kanji::getLiteral, Function.identity()));
            results = kanjiLiterals.stream()
                    .map(foundByLiteral::get)
                    .filter(Objects::nonNull)
                    .toList();
        } else {
            String pattern = "%" + QueryNormalizer.escapeLike(normalized) + "%";
            results = kanjiRepository.findByMeaning(langCode, pattern, limit);
            if (results.isEmpty() && !"en".equals(langCode)) {
                results = kanjiRepository.findByMeaning("en", pattern, limit);
            }
        }

        return results.stream()
                .map(k -> toDto(k, langCode))
                .toList();
    }

    private KanjiDto toDto(Kanji k, String langCode) {
        List<String> meanings = extractMeanings(k, langCode);
        if (meanings.isEmpty() && !"en".equals(langCode)) {
            meanings = extractMeanings(k, "en");
        }

        List<String> onyomi = extractReadings(k, "on");
        List<String> kunyomi = extractReadings(k, "kun");

        int jlpt = k.getJlpt() != null ? k.getJlpt() : 0;
        int grade = k.getGrade() != null ? k.getGrade() : 0;
        String radical = RadicalMapper.toChar(k.getRadicalNumber());

        return new KanjiDto(
                k.getLiteral(),
                meanings,
                onyomi,
                kunyomi,
                jlpt,
                grade,
                k.getStrokeCount(),
                k.getFrequency(),
                radical
        );
    }

    private List<String> extractMeanings(Kanji k, String langCode) {
        return k.getMeanings().stream()
                .filter(m -> langCode.equals(m.getLang()))
                .sorted(Comparator.comparingInt(KanjiMeaning::getPosition))
                .map(KanjiMeaning::getText)
                .toList();
    }

    private List<String> extractReadings(Kanji k, String type) {
        return k.getReadings().stream()
                .filter(r -> type.equals(r.getType()))
                .sorted(Comparator.comparingInt(KanjiReading::getPosition))
                .map(KanjiReading::getValue)
                .toList();
    }
}
