package com.takoba.api.dto.request;

import com.takoba.api.model.Language;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record KanjiSearchRequest(
        @NotBlank(message = "Query cannot be blank")
        @Size(max = 200, message = "Query cannot exceed 200 characters")
        String query,
        @NotNull(message = "Language cannot be null")
        Language language
) {
}
