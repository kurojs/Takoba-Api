package com.takoba.api.service;

import com.takoba.api.config.CacheConfig;
import com.takoba.api.dto.request.TranslateRequest;
import com.takoba.api.service.client.GoogleTranslateClient;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TranslateService {

    private final GoogleTranslateClient googleTranslateClient;

    /**
     * Cached by (text, source, target). The key is a List, not a joined string, so
     * {@code ("a|b", "c")} and {@code ("a", "b|c")} never collide. Exceptions are not cached.
     */
    @Cacheable(cacheNames = CacheConfig.TRANSLATIONS,
            key = "T(java.util.List).of(#p0.text(), #p0.source(), #p0.target())")
    public String translate(TranslateRequest req) {
        return googleTranslateClient.translate(req.text(), req.source(), req.target());
    }
}
