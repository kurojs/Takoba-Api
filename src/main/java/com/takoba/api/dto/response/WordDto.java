package com.takoba.api.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record WordDto(
        ReadingDto reading,
        boolean common,
        List<PitchItemDto> pitch,
        List<SenseDto> senses
) {
}
