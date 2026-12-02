package com.takoba.api.service.text;

import java.text.Normalizer;
import java.util.regex.Pattern;

public final class QueryNormalizer {

    private static final Pattern JAPANESE_PATTERN =
            Pattern.compile("[\\p{IsHiragana}\\p{IsKatakana}\\p{IsHan}]");

    private QueryNormalizer() {
    }

    public static String normalize(String s) {
        if (s == null) {
            return "";
        }
        return Normalizer.normalize(s.trim(), Normalizer.Form.NFKC);
    }

    public static boolean isJapanese(String s) {
        if (s == null || s.isEmpty()) {
            return false;
        }
        return JAPANESE_PATTERN.matcher(s).find();
    }

    public static String escapeLike(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
