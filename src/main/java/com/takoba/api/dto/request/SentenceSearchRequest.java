package com.takoba.api.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.takoba.api.model.Language;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SentenceSearchRequest(
        @NotBlank(message = "Query cannot be blank")
        @Size(max = 100, message = "Query cannot exceed 100 characters")
        String query,
        @NotNull(message = "Language cannot be null")
        Language language,
        // Optional, like in the original Jotoba API. Boolean (not boolean): Jackson 3 rejects a missing primitive.
        @JsonProperty("no_english")
        Boolean noEnglish
) {
}
