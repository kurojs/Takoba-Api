package com.takoba.api.controller;

import com.takoba.api.service.StrokeService;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class KanjiController {

    private final StrokeService strokeService;

    @GetMapping(value = "/kanji/{literal}/strokes", produces = "image/svg+xml")
    public ResponseEntity<String> strokes(
            @PathVariable
            @Pattern(regexp = "^\\p{IsHan}$", message = "literal must be a single Han ideograph")
            String literal
    ) {
        String svg = strokeService.svgFor(literal);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic())
                .body(svg);
    }
}
