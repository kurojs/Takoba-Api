package com.takoba.api.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class FuriganaService {

    private static final Pattern HAN_PATTERN = Pattern.compile("\\p{IsHan}");

    private final KuromojiTokenizer kuromojiTokenizer;

    public String toFurigana(String text) {
        if (text == null || !containsKanji(text)) {
            return null;
        }

        StringBuilder result = new StringBuilder();
        for (KuromojiTokenizer.Token token : kuromojiTokenizer.tokens(text)) {
            String surface = token.surface();
            String reading = token.reading();
            if (!containsKanji(surface) || reading == null || reading.isEmpty() || surface.equals(reading)) {
                result.append(surface);
            } else {
                result.append(formatToken(surface, reading));
            }
        }

        String formatted = result.toString();
        return formatted.equals(text) ? null : formatted;
    }

    private String formatToken(String surface, String reading) {
        List<Segment> segments = splitSegments(surface);
        StringBuilder out = new StringBuilder();
        int readPos = 0;

        for (int i = 0; i < segments.size(); i++) {
            Segment current = segments.get(i);
            if (!current.isKanji) {
                String normalizedKana = katakanaToHiragana(current.text);
                if (reading.startsWith(normalizedKana, readPos)) {
                    readPos += normalizedKana.length();
                } else {
                    return surface + "(" + reading + ")";
                }
                out.append(current.text);
            } else if (i == segments.size() - 1) {
                String kanjiReading = reading.substring(readPos);
                if (kanjiReading.isEmpty()) {
                    return surface + "(" + reading + ")";
                }
                out.append(current.text).append('(').append(kanjiReading).append(')');
                readPos = reading.length();
            } else {
                String nextKana = katakanaToHiragana(segments.get(i + 1).text);
                int nextIdx = reading.indexOf(nextKana, readPos + 1);
                if (nextIdx <= readPos) {
                    return surface + "(" + reading + ")";
                }
                out.append(current.text).append('(').append(reading, readPos, nextIdx).append(')');
                readPos = nextIdx;
            }
        }

        return out.toString();
    }

    private List<Segment> splitSegments(String surface) {
        List<Segment> segments = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean currentKanji = isHanCodePoint(surface.codePointAt(0));

        int i = 0;
        while (i < surface.length()) {
            int cp = surface.codePointAt(i);
            boolean isKanji = isHanCodePoint(cp);
            if (isKanji != currentKanji && !current.isEmpty()) {
                segments.add(new Segment(current.toString(), currentKanji));
                current.setLength(0);
                currentKanji = isKanji;
            }
            current.appendCodePoint(cp);
            i += Character.charCount(cp);
        }
        if (!current.isEmpty()) {
            segments.add(new Segment(current.toString(), currentKanji));
        }
        return segments;
    }

    private boolean containsKanji(String s) {
        return HAN_PATTERN.matcher(s).find();
    }

    private boolean isHanCodePoint(int codePoint) {
        return Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN;
    }

    private String katakanaToHiragana(String input) {
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c >= '\u30A1' && c <= '\u30F6') {
                sb.append((char) (c - 0x60));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private record Segment(String text, boolean isKanji) {
    }
}
