package com.takoba.api.service;

import com.takoba.api.config.CacheConfig;
import com.takoba.api.service.client.PodAudioClient;
import com.takoba.api.service.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AudioService {

    private final PodAudioClient podAudioClient;

    /**
     * Cached by (kanji, kana). A missing clip throws, so it is not cached and is looked up again next time.
     */
    @Cacheable(cacheNames = CacheConfig.AUDIO, key = "T(java.util.List).of(#p0, #p1)")
    public byte[] audioFor(String kanji, String kana) {
        return podAudioClient.fetch(kanji, kana)
                .orElseThrow(() -> new ResourceNotFoundException("No JapanesePod101 audio found for this word"));
    }
}
