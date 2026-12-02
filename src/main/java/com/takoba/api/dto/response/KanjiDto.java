package com.takoba.api.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record KanjiDto(
        String literal,
        List<String> meanings,
        List<String> onyomi,
        List<String> kunyomi,
        int jlpt,
        int grade,
        @JsonProperty("stroke_count")
        int strokeCount,
        Integer frequency,
        String radical
) {
}
