package com.takoba.api.service.text;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class MoraSplitter {

    private static final Set<Character> SMALL_KANA = Set.of(
            'ぁ', 'ぃ', 'ぅ', 'ぇ', 'ぉ', 'ゃ', 'ゅ', 'ょ', 'ゎ', 'ゕ', 'ゖ',
            'ァ', 'ィ', 'ゥ', 'ェ', 'ォ', 'ャ', 'ュ', 'ョ', 'ヮ', 'ヵ', 'ヶ'
    );

    private MoraSplitter() {
    }

    public static List<String> split(String kana) {
        if (kana == null || kana.isEmpty()) {
            return List.of();
        }
        List<String> moras = new ArrayList<>();
        for (int i = 0; i < kana.length(); i++) {
            char c = kana.charAt(i);
            if (SMALL_KANA.contains(c) && !moras.isEmpty()) {
                int last = moras.size() - 1;
                moras.set(last, moras.get(last) + c);
            } else {
                moras.add(String.valueOf(c));
            }
        }
        return List.copyOf(moras);
    }
}
