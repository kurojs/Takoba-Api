package com.tofu.api.service.client;

import com.tofu.api.config.AppProperties;
import com.tofu.api.service.exception.ExternalServiceException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.HtmlUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Unofficial Google Translate endpoints, the same two Tofu uses today.
 * First {@code translate-pa} (HTML-escaped lines, API key header); if it fails, the legacy
 * {@code translate_a/single} endpoint. If both fail, {@link ExternalServiceException} (502).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GoogleTranslateClient {

    static final String PA_ENDPOINT = "https://translate-pa.googleapis.com/v1/translateHtml";
    static final String LEGACY_URL =
            "https://translate.googleapis.com/translate_a/single?client=gtx&sl={sl}&tl={tl}&dt=t&q={q}";

    private static final MediaType JSON_PROTOBUF =
            MediaType.parseMediaType("application/json+protobuf");

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final AppProperties appProperties;

    public String translate(String text, String source, String target) {
        long startedAt = System.nanoTime();

        Optional<String> result = hasApiKey() ? translatePa(text, source, target) : Optional.empty();
        if (result.isPresent()) {
            return result.get();
        }

        // Do not start a second slow call when the first one already used the whole timeout budget.
        if (System.nanoTime() - startedAt < appProperties.http().timeout().toNanos()) {
            result = translateLegacy(text, source, target);
            if (result.isPresent()) {
                return result.get();
            }
        }

        throw new ExternalServiceException("Google Translate is unavailable");
    }

    private boolean hasApiKey() {
        String key = appProperties.googleTranslateKey();
        return key != null && !key.isBlank();
    }

    private Optional<String> translatePa(String text, String source, String target) {
        String[] lines = text.split("\n", -1);
        List<String> payload = new ArrayList<>();
        for (String line : lines) {
            if (!line.isBlank()) {
                payload.add(escapeHtml(line));
            }
        }
        if (payload.isEmpty()) {
            return Optional.of(text);
        }

        try {
            String body = objectMapper.writeValueAsString(List.of(List.of(payload, source, target), "te_lib"));
            // Send UTF-8 bytes explicitly: a String body would be written with the converter's
            // default charset, which mangles non-Latin text (e.g. Japanese) into '?'.
            String response = restClient.post()
                    .uri(PA_ENDPOINT)
                    .contentType(JSON_PROTOBUF)
                    .header("X-Goog-API-Key", appProperties.googleTranslateKey())
                    .body(body.getBytes(StandardCharsets.UTF_8))
                    .retrieve()
                    .body(String.class);
            if (response == null || response.isBlank()) {
                return Optional.empty();
            }

            JsonNode translated = objectMapper.readTree(response).path(0);
            if (!translated.isArray()) {
                return Optional.empty();
            }

            String[] result = lines.clone();
            int next = 0;
            for (int i = 0; i < lines.length; i++) {
                if (lines[i].isBlank()) {
                    continue;
                }
                JsonNode item = translated.path(next++);
                if (!item.isMissingNode() && !item.isNull()) {
                    result[i] = decodeEntities(item.asText());
                }
            }
            return Optional.of(String.join("\n", result));
        } catch (RuntimeException e) {
            log.warn("translate-pa failed: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private Optional<String> translateLegacy(String text, String source, String target) {
        try {
            String response = restClient.get()
                    .uri(LEGACY_URL, source, target, text)
                    .retrieve()
                    .body(String.class);
            if (response == null || response.isBlank()) {
                return Optional.empty();
            }

            JsonNode segments = objectMapper.readTree(response).path(0);
            if (!segments.isArray()) {
                return Optional.empty();
            }

            StringBuilder translated = new StringBuilder();
            for (JsonNode segment : segments) {
                JsonNode first = segment.path(0);
                if (segment.isArray() && !first.isMissingNode() && !first.isNull()) {
                    translated.append(first.asText());
                }
            }
            return Optional.of(translated.toString());
        } catch (RuntimeException e) {
            log.warn("translate_a/single failed: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private static String escapeHtml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String decodeEntities(String text) {
        return HtmlUtils.htmlUnescape(text).replace("&apos;", "'");
    }
}
