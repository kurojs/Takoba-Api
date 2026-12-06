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

/**
 * Renders KanjiVG stroke data the way Jotoba does: a horizontal filmstrip of
 * {@code N} frames (one per stroke), where frame {@code k} shows strokes {@code 0..k}
 * with the newest stroke highlighted and the previous ones muted. A faint calligraphy
 * grid sits underneath. Single accent colour (green) plus a neutral muted tone for
 * history, no numbers — the same look the extension used to consume from Jotoba's
 * {@code /resource/kanji/frames/{literal}} endpoint.
 *
 * <p>Geometry is reused verbatim from KanjiVG (CC BY-SA 3.0).</p>
 */
@Service
@RequiredArgsConstructor
public class StrokeService {

    /** Size of a single frame; KanjiVG's native viewBox is 109x109. */
    private static final int FRAME = 109;

    /** Colour of the stroke being drawn in a frame (the "current" stroke). */
    static final String INK = "#40c057";
    /** Colour of strokes already drawn earlier in the same frame. */
    static final String MUTED = "#adb5bd";
    /** Calligraphy grid / frame border colour. */
    static final String GRID = "#ddd";

    private static final Pattern STROKE_PATH =
            Pattern.compile("<path\\b[^>]*?\\bd=\"([^\"]*)\"");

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

    static String render(String kanjiVg) {
        List<String> strokes = new ArrayList<>();
        Matcher pathMatcher = STROKE_PATH.matcher(kanjiVg);
        while (pathMatcher.find()) {
            strokes.add(pathMatcher.group(1));
        }

        int count = strokes.size();
        int width = Math.max(count, 1) * FRAME;

        StringBuilder svg = new StringBuilder(2048);
        svg.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        svg.append("<!-- Stroke order generated from KanjiVG (CC BY-SA 3.0, https://kanjivg.tagaini.net) -->\n");
        svg.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(width)
                .append("\" height=\"").append(FRAME)
                .append("\" viewBox=\"0 0 ").append(width).append(' ').append(FRAME).append("\">\n");

        // Calligraphy grid: frame borders, vertical dividers and dashed centre guides.
        svg.append("<g fill=\"none\" stroke=\"").append(GRID).append("\" stroke-width=\"2\">\n");
        svg.append(line(1, 1, width - 1, 1));
        svg.append(line(1, 1, 1, FRAME - 1));
        svg.append(line(1, FRAME - 1, width - 1, FRAME - 1));
        svg.append(line(width - 1, 1, width - 1, FRAME - 1));
        for (int k = 1; k < count; k++) {
            svg.append(line(k * FRAME, 1, k * FRAME, FRAME - 1));
        }
        svg.append("<line x1=\"1\" y1=\"54.5\" x2=\"").append(width - 1)
                .append("\" y2=\"54.5\" stroke-dasharray=\"3 3\"/>\n");
        for (int k = 0; k < count; k++) {
            double cx = FRAME / 2.0 + k * FRAME;
            svg.append("<line x1=\"").append(fmt(cx)).append("\" y1=\"1\" x2=\"").append(fmt(cx))
                    .append("\" y2=\"").append(FRAME - 1).append("\" stroke-dasharray=\"3 3\"/>\n");
        }
        svg.append("</g>\n");

        // One frame per stroke: frame k draws strokes 0..k, newest in ink, earlier muted.
        for (int k = 0; k < count; k++) {
            svg.append("<g transform=\"translate(").append(k * FRAME).append(",0)\">\n");
            for (int j = 0; j <= k; j++) {
                svg.append("<path fill=\"none\" stroke=\"")
                        .append(j == k ? INK : MUTED)
                        .append("\" stroke-width=\"3\" stroke-linecap=\"round\" stroke-linejoin=\"round\" d=\"")
                        .append(strokes.get(j)).append("\"/>\n");
            }
            svg.append("</g>\n");
        }

        svg.append("</svg>\n");
        return svg.toString();
    }

    private static String line(int x1, int y1, int x2, int y2) {
        return "<line x1=\"" + x1 + "\" y1=\"" + y1 + "\" x2=\"" + x2 + "\" y2=\"" + y2 + "\"/>\n";
    }

    private static String fmt(double value) {
        if (value == Math.rint(value)) {
            return Long.toString((long) value);
        }
        return String.valueOf(value);
    }
}
