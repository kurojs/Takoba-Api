package com.takoba.api.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record SentenceDto(
        String content,
        String translation,
        String eng
) {
}
