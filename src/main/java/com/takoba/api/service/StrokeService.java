package com.takoba.api.service;

import com.takoba.api.config.AppProperties;
import com.takoba.api.service.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

@Service
@RequiredArgsConstructor
public class StrokeService {

    private final AppProperties appProperties;

    public String svgFor(String literal) {
        int codePoint = literal.codePointAt(0);
        String fileName = String.format("%05x.svg", codePoint);
        Path svgPath = appProperties.dataDir().resolve("kanjivg").resolve(fileName);

        if (!Files.isRegularFile(svgPath)) {
            throw new ResourceNotFoundException("KanjiVG SVG not found for: " + literal);
        }

        try {
            return Files.readString(svgPath, StandardCharsets.UTF_8);
        } catch (IOException _) {
            throw new ResourceNotFoundException("Failed to read KanjiVG SVG for: " + literal);
        }
    }
}
