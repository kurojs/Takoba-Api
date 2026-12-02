package com.takoba.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record TranslateRequest(
        @NotBlank(message = "Text cannot be blank")
        @Size(max = 5000, message = "Text cannot exceed 5000 characters")
        String text,
        @NotBlank(message = "Source cannot be blank")
        @Pattern(regexp = "^(auto|[a-z]{2}(-[A-Za-z]{2,4})?)$", message = "Source must be 'auto' or a valid language code")
        String source,
        @NotBlank(message = "Target cannot be blank")
        @Pattern(regexp = "^[a-z]{2}(-[A-Za-z]{2,4})?$", message = "Target must be a valid language code")
        String target
) {
}
