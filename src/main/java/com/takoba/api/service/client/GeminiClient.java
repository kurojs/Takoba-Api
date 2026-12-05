package com.takoba.api.service.client;

import com.takoba.api.service.exception.ExternalServiceException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

/**
 * Calls {@code generateContent} on the Gemini API with the caller's own key.
 * The key goes in the {@code x-goog-api-key} header (never in the URL) and is never logged.
 */
@Component
@RequiredArgsConstructor
public class GeminiClient {

    static final String MODELS_URL = "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent";
    static final String NO_RESPONSE = "⚠️ No response from AI";

    /**
     * One conversation turn. {@code role} is {@code user} or {@code model}.
     */
    public record Turn(String role, String text) {
    }

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public String generate(String model, String apiKey, List<Turn> turns) {
        List<Map<String, Object>> contents = turns.stream()
                .map(turn -> Map.<String, Object>of(
                        "role", turn.role(),
                        "parts", List.of(Map.of("text", turn.text()))))
                .toList();

        try {
            String body = objectMapper.writeValueAsString(Map.of("contents", contents));
            String response = restClient.post()
                    .uri(MODELS_URL, model)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("x-goog-api-key", apiKey)
                    .body(body)
                    .retrieve()
                    .body(String.class);
            if (response == null || response.isBlank()) {
                return NO_RESPONSE;
            }

            JsonNode text = objectMapper.readTree(response)
                    .path("candidates").path(0)
                    .path("content").path("parts").path(0)
                    .path("text");
            if (text.isMissingNode() || text.isNull() || text.asText().isBlank()) {
                return NO_RESPONSE;
            }
            return text.asText();
        } catch (RestClientResponseException e) {
            // Only the status: the response body is not forwarded to the client.
            throw new ExternalServiceException("Gemini API error (" + e.getStatusCode().value() + ")", e);
        } catch (RestClientException e) {
            throw new ExternalServiceException("Gemini API is unreachable", e);
        } catch (JacksonException e) {
            throw new ExternalServiceException("Gemini API returned an invalid response", e);
        }
    }
}
