package com.takoba.api.controller;

import com.takoba.api.dto.request.AiExplainRequest;
import com.takoba.api.dto.response.AiExplainResponse;
import com.takoba.api.service.AiService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AiController {

    private final AiService aiService;

    @PostMapping("/ai/explain")
    public AiExplainResponse explain(
            @Valid @RequestBody AiExplainRequest req,
            @RequestHeader("X-Gemini-Key")
            @NotBlank(message = "X-Gemini-Key cannot be blank")
            @Size(max = 200, message = "X-Gemini-Key cannot exceed 200 characters")
            String apiKey
    ) {
        return new AiExplainResponse(aiService.explain(req, apiKey));
    }
}
