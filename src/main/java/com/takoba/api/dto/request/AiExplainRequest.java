package com.takoba.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AiExplainRequest(
        @NotBlank(message = "Query cannot be blank")
        @Size(max = 2000, message = "Query cannot exceed 2000 characters")
        String query,
        @NotBlank(message = "Model cannot be blank")
        @Pattern(regexp = "^[A-Za-z0-9._-]{1,64}$", message = "Model must be a valid model identifier")
        String model,
        @NotBlank(message = "Language cannot be blank")
        @Size(max = 40, message = "Language cannot exceed 40 characters")
        String language,
        @Size(max = 4000, message = "Custom prompt cannot exceed 4000 characters")
        String customPrompt
) {
}
