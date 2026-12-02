package com.takoba.api.service.text;

import java.text.Normalizer;

public final class RadicalMapper {

    private RadicalMapper() {
    }

    public static String toChar(int n) {
        if (n < 1 || n > 214) {
            throw new IllegalArgumentException("Radical number must be between 1 and 214, got: " + n);
        }
        String kangxi = String.valueOf((char) (0x2F00 + n - 1));
        return Normalizer.normalize(kangxi, Normalizer.Form.NFKC);
    }
}
