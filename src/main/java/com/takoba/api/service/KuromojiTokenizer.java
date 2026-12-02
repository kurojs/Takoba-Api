package com.takoba.api.service;

import com.atilika.kuromoji.ipadic.Tokenizer;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class KuromojiTokenizer {

    private Tokenizer tokenizer;

    @PostConstruct
    public void init() {
        this.tokenizer = new Tokenizer();
    }

    public List<Token> tokens(String text) {
        if (text == null || text.isEmpty()) {
            return List.of();
        }
        return tokenizer.tokenize(text).stream()
                .map(t -> {
                    String baseForm = "*".equals(t.getBaseForm()) ? t.getSurface() : t.getBaseForm();
                    String rawReading = t.getReading();
                    String reading = (rawReading == null || "*".equals(rawReading))
                            ? ""
                            : katakanaToHiragana(rawReading);
                    return new Token(t.getSurface(), baseForm, reading, t.getPartOfSpeechLevel1());
                })
                .toList();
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

    public record Token(String surface, String baseForm, String reading, String pos1) {
    }
}
