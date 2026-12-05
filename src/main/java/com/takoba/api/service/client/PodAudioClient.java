package com.takoba.api.service.client;

import com.takoba.api.service.exception.ExternalServiceException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.util.Optional;

/**
 * JapanesePod101 word audio. Same rule Takoba uses today: real word clips are 1-3 KB, while the
 * endpoint answers an unknown word with a generic ~52 KB clip. So anything that is not audio, or
 * is smaller than 64 B or larger than 16 KB, counts as "no audio".
 */
@Component
@RequiredArgsConstructor
public class PodAudioClient {

    static final String URL = "https://assets.languagepod101.com/dictionary/japanese/audiomp3.php?kanji={kanji}&kana={kana}";
    static final int MIN_BYTES = 64;
    static final int MAX_BYTES = 16 * 1024;

    private final RestClient restClient;

    public Optional<byte[]> fetch(String kanji, String kana) {
        try {
            return restClient.get()
                    .uri(URL, kanji == null ? "" : kanji, kana == null ? "" : kana)
                    .exchange((request, response) -> {
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            return Optional.<byte[]>empty();
                        }
                        String contentType = response.getHeaders().getFirst(HttpHeaders.CONTENT_TYPE);
                        if (contentType == null || !contentType.contains("audio")) {
                            return Optional.<byte[]>empty();
                        }
                        // Read one byte past the limit to know it is too large without loading it all.
                        byte[] audio = response.getBody().readNBytes(MAX_BYTES + 1);
                        if (audio.length < MIN_BYTES || audio.length > MAX_BYTES) {
                            return Optional.<byte[]>empty();
                        }
                        return Optional.of(audio);
                    });
        } catch (ResourceAccessException e) {
            throw new ExternalServiceException("JapanesePod101 is unreachable", e);
        }
    }
}
