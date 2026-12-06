package com.tofu.api.service;

import com.tofu.api.config.AppProperties;
import com.tofu.api.service.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class StrokeService {

    /**
     * Vivid, stroke-by-stroke palette. Each stroke gets its own colour so the drawing
     * order is readable at a glance. Colours are picked to stay legible on both light
     * and dark backgrounds.
     */
    private static final String[] PALETTE = {
            "#e63946", "#f3722c", "#f9a826", "#43aa8b", "#277da1",
            "#6a4c93", "#b5179e", "#118ab2", "#06a77d", "#ef476f"
    };

    private static final Pattern STROKE_PATH =
            Pattern.compile("<path\\b[^>]*?\\bd=\"([^\"]*)\"");
    private static final Pattern STROKE_NUMBER =
            Pattern.compile("<text\\b[^>]*?transform=\"matrix\\(1 0 0 1 (-?[0-9.]+) (-?[0-9.]+)\\)\"[^>]*?>\\s*(\\d+)\\s*</text>");

    /** Per-stroke animation delay, in milliseconds. */
    private static final double STROKE_MS = 300;

    private final AppProperties appProperties;

    public String svgFor(String literal) {
        int codePoint = literal.codePointAt(0);
        String fileName = String.format("%05x.svg", codePoint);
        Path svgPath = appProperties.dataDir().resolve("kanjivg").resolve(fileName);

        if (!Files.isRegularFile(svgPath)) {
            throw new ResourceNotFoundException("KanjiVG SVG not found for: " + literal);
        }

        try {
            return render(Files.readString(svgPath, StandardCharsets.UTF_8));
        } catch (IOException _) {
            throw new ResourceNotFoundException("Failed to read KanjiVG SVG for: " + literal);
        }
    }

    /**
     * Turns a raw KanjiVG SVG into a coloured, animated stroke-order SVG.
     *
     * <p>The stroke geometry and the number positions are reused verbatim from KanjiVG;
     * only the presentation changes: one colour per stroke, a numbered badge per stroke,
     * and a CSS draw-in animation. The dash animation lives in the {@code <style>} block,
     * so renderers that ignore CSS (e.g. static rasterisers) still show fully drawn,
     * coloured strokes instead of dotted ones.</p>
     */
    static String render(String kanjiVg) {
        List<String> strokes = new ArrayList<>();
        Matcher pathMatcher = STROKE_PATH.matcher(kanjiVg);
        while (pathMatcher.find()) {
            strokes.add(pathMatcher.group(1));
        }

        List<double[]> numberPositions = new ArrayList<>();
        List<String> numberLabels = new ArrayList<>();
        Matcher numberMatcher = STROKE_NUMBER.matcher(kanjiVg);
        while (numberMatcher.find()) {
            numberPositions.add(new double[]{
                    Double.parseDouble(numberMatcher.group(1)),
                    Double.parseDouble(numberMatcher.group(2))
            });
            numberLabels.add(numberMatcher.group(3));
        }

        StringBuilder svg = new StringBuilder(4096);
        svg.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        svg.append("<!-- Stroke order generated from KanjiVG (CC BY-SA 3.0, https://kanjivg.tagaini.net) -->\n");
        svg.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"109\" height=\"109\" viewBox=\"0 0 109 109\">\n");

        svg.append("<style>")
                .append("@keyframes tofu-draw{from{stroke-dashoffset:1}to{stroke-dashoffset:0}}")
                .append(".tofu-s{fill:none;stroke-width:3;stroke-linecap:round;stroke-linejoin:round;")
                .append("stroke-dasharray:1;stroke-dashoffset:0;animation:tofu-draw .3s ease-out both}")
                .append(".tofu-grid{fill:none;stroke:#8a8f98;stroke-width:.5;stroke-dasharray:3 2;opacity:.45}")
                .append(".tofu-num{font-family:ui-sans-serif,system-ui,-apple-system,'Segoe UI',sans-serif;")
                .append("font-weight:700;font-size:7px;text-anchor:middle;dominant-baseline:central}")
                .append("</style>\n");

        // Faint guide lines, like a calligraphy grid.
        svg.append("<g class=\"tofu-grid\"><path d=\"M54.5,0V109\"/><path d=\"M0,54.5H109\"/></g>\n");

        // Stroke paths: one colour per stroke, drawn one after another.
        svg.append("<g>\n");
        for (int i = 0; i < strokes.size(); i++) {
            String color = PALETTE[i % PALETTE.length];
            long delay = Math.round(i * STROKE_MS);
            svg.append("<path class=\"tofu-s\" pathLength=\"1\" d=\"").append(strokes.get(i))
                    .append("\" stroke=\"").append(color)
                    .append("\" style=\"animation-delay:").append(delay).append("ms\"/>\n");
        }
        svg.append("</g>\n");

        // Numbered badges, reusing the KanjiVG stroke-number anchor positions.
        svg.append("<g>\n");
        int badges = Math.min(strokes.size(), numberPositions.size());
        for (int i = 0; i < badges; i++) {
            String color = PALETTE[i % PALETTE.length];
            String x = fmt(numberPositions.get(i)[0]);
            String y = fmt(numberPositions.get(i)[1]);
            svg.append("<circle cx=\"").append(x).append("\" cy=\"").append(y)
                    .append("\" r=\"5.4\" fill=\"").append(color)
                    .append("\" stroke=\"#0b0b0f\" stroke-width=\"0.6\"/>\n");
            svg.append("<text class=\"tofu-num\" x=\"").append(x).append("\" y=\"").append(y)
                    .append("\" fill=\"#ffffff\">").append(numberLabels.get(i)).append("</text>\n");
        }
        svg.append("</g>\n");

        svg.append("</svg>\n");
        return svg.toString();
    }

    private static String fmt(double value) {
        if (value == Math.rint(value)) {
            return Long.toString((long) value);
        }
        return String.valueOf(value);
    }
}
