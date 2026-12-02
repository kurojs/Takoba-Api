package com.takoba.api.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.ALWAYS)
public record FuriganaResponse(
        String furigana
) {
}
