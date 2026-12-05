package com.takoba.api.service;

import com.takoba.api.dto.request.AiExplainRequest;
import com.takoba.api.service.client.GeminiClient;
import com.takoba.api.service.client.GeminiClient.Turn;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Builds the same conversation Takoba builds in {@code gemini.ts}:
 * optional custom prompt, then the system prompt (with the answer language), then the user's query.
 * Not cached: the answer depends on the caller's own prompt and key.
 */
@Service
public class AiService {

    static final String CUSTOM_PROMPT_ACK = "Understood. I will follow these instructions for every response.";
    static final String SYSTEM_PROMPT_ACK = "Understood. I'll provide clear pedagogical explanations.";

    private final GeminiClient geminiClient;
    private final String systemPrompt;

    public AiService(GeminiClient geminiClient,
                     @Value("classpath:prompts/explain-system.txt") Resource systemPromptResource) {
        this.geminiClient = geminiClient;
        this.systemPrompt = read(systemPromptResource);
    }

    public String explain(AiExplainRequest req, String apiKey) {
        List<Turn> turns = new ArrayList<>();

        String customPrompt = req.customPrompt() == null ? "" : req.customPrompt().trim();
        if (!customPrompt.isEmpty()) {
            turns.add(new Turn("user", customPrompt));
            turns.add(new Turn("model", CUSTOM_PROMPT_ACK));
        }

        turns.add(new Turn("user", systemPrompt + "\n\nRespond in " + req.language() + "."));
        turns.add(new Turn("model", SYSTEM_PROMPT_ACK));
        turns.add(new Turn("user", req.query()));

        return geminiClient.generate(req.model(), apiKey, turns);
    }

    private static String read(Resource resource) {
        try {
            return StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8).strip();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read the AI system prompt: " + resource, e);
        }
    }
}
