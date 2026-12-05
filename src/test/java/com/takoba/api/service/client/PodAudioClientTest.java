package com.takoba.api.service.client;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class PodAudioClientTest {

    private static final MediaType AUDIO_MPEG = MediaType.parseMediaType("audio/mpeg");

    private MockRestServiceServer server;
    private PodAudioClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new PodAudioClient(builder.build());
    }

    // queryParam compares the raw value, so the UTF-8 percent-encoding is what is expected on the wire
    private static final String KANJI_ENCODED = "%E9%A3%9F%E3%81%B9%E3%82%8B";  // 食べる
    private static final String KANA_ENCODED = "%E3%81%9F%E3%81%B9%E3%82%8B";   // たべる

    private void respondWith(byte[] body, MediaType contentType) {
        server.expect(requestTo(startsWith("https://assets.languagepod101.com/dictionary/japanese/audiomp3.php")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(queryParam("kanji", KANJI_ENCODED))
                .andExpect(queryParam("kana", KANA_ENCODED))
                .andRespond(withSuccess(body, contentType));
    }

    @Test
    void fetch_returnsTheAudioWhenItIsAudioAndTheSizeIsInRange() {
        byte[] audio = new byte[2_000];
        respondWith(audio, AUDIO_MPEG);

        Optional<byte[]> result = client.fetch("食べる", "たべる");

        assertThat(result).hasValue(audio);
        server.verify();
    }

    @Test
    void fetch_acceptsBothSizeBoundaries() {
        respondWith(new byte[PodAudioClient.MIN_BYTES], AUDIO_MPEG);
        assertThat(client.fetch("食べる", "たべる")).isPresent();

        server.reset();
        respondWith(new byte[PodAudioClient.MAX_BYTES], AUDIO_MPEG);
        assertThat(client.fetch("食べる", "たべる")).isPresent();
    }

    @Test
    void fetch_returnsEmptyWhenTheClipIsSmallerThanTheMinimum() {
        respondWith(new byte[PodAudioClient.MIN_BYTES - 1], AUDIO_MPEG);

        assertThat(client.fetch("食べる", "たべる")).isEmpty();
    }

    @Test
    void fetch_returnsEmptyWhenTheClipIsLargerThanTheMaximum() {
        // the generic "word not found" clip is around 52 KB
        respondWith(new byte[52 * 1024], AUDIO_MPEG);
        assertThat(client.fetch("食べる", "たべる")).isEmpty();

        server.reset();
        respondWith(new byte[PodAudioClient.MAX_BYTES + 1], AUDIO_MPEG);
        assertThat(client.fetch("食べる", "たべる")).isEmpty();
    }

    @Test
    void fetch_returnsEmptyWhenTheResponseIsNotAudio() {
        respondWith(new byte[2_000], MediaType.TEXT_HTML);

        assertThat(client.fetch("食べる", "たべる")).isEmpty();
    }

    @Test
    void fetch_returnsEmptyOnHttpErrors() {
        server.expect(requestTo(startsWith("https://assets.languagepod101.com/")))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThat(client.fetch("食べる", "たべる")).isEmpty();
    }
}
