package com.takoba.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FuriganaRequest(
        @NotBlank(message = "Text cannot be blank")
        @Size(max = 2000, message = "Text cannot exceed 2000 characters")
        String text
) {
}
