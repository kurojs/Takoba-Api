package com.tofu.api.service;

import com.tofu.api.config.AppProperties;
import com.tofu.api.service.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StrokeServiceTest {

    @TempDir
    Path tempDir;

    private static final String RAW_KANJIVG = """
            <svg xmlns="http://www.w3.org/2000/svg" width="109" height="109" viewBox="0 0 109 109">
            <g id="kvg:StrokePaths_00000" style="fill:none;stroke:#000000;stroke-width:3">
            <g id="kvg:00000">
            <path id="kvg:00000-s1" kvg:type="x" d="M10,10 L90,90"/>
            <path id="kvg:00000-s2" kvg:type="y" d="M10,90 L90,10"/>
            </g>
            </g>
            <g id="kvg:StrokeNumbers_00000" style="font-size:8;fill:#808080">
            <text transform="matrix(1 0 0 1 12 12)">1</text>
            <text transform="matrix(1 0 0 1 80 20)">2</text>
            </g>
            </svg>
            """;

    @Test
    void svgFor_readsHexPaddedFileAndRendersItOrThrowsWhenMissing() throws Exception {
        Path kanjivgDir = Files.createDirectory(tempDir.resolve("kanjivg"));
        Files.writeString(kanjivgDir.resolve("06c34.svg"), RAW_KANJIVG);

        AppProperties props = mock(AppProperties.class);
        when(props.dataDir()).thenReturn(tempDir);

        StrokeService service = new StrokeService(props);

        String svg = service.svgFor("水");
        assertThat(svg).contains("</svg>");
        assertThat(svg).contains("stroke=\"#40c057\"");

        assertThatThrownBy(() -> service.svgFor("龍"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void render_makesOneFramePerStrokeWithAFilmstripWidth() {
        String svg = StrokeService.render(RAW_KANJIVG);

        // Two strokes -> a two-frame filmstrip, 109px per frame.
        assertThat(svg).contains("width=\"218\"");
        assertThat(svg).contains("viewBox=\"0 0 218 109\"");
    }

    @Test
    void render_drawsCumulativeStrokesPerFrameWithNewestInkAndEarlierMuted() {
        String svg = StrokeService.render(RAW_KANJIVG);

        // frame 0: stroke 0 (ink). frame 1: stroke 0 (muted) + stroke 1 (ink) = 3 paths.
        assertThat(count(svg, "<path")).isEqualTo(3);
        assertThat(count(svg, "stroke=\"" + StrokeService.INK + "\"")).isEqualTo(2);
        assertThat(count(svg, "stroke=\"" + StrokeService.MUTED + "\"")).isEqualTo(1);

        // frame 1 is translated by exactly one frame width.
        assertThat(svg).contains("transform=\"translate(0,0)\"");
        assertThat(svg).contains("transform=\"translate(109,0)\"");
    }

    @Test
    void render_usesASingleAccentColourAndNoNumbersOrRainbow() {
        String svg = StrokeService.render(RAW_KANJIVG);

        // No leftover KanjiVG numbers, no per-stroke rainbow palette.
        assertThat(svg).doesNotContain("<text");
        assertThat(svg).doesNotContain("#000000");
        assertThat(svg).doesNotContain("#e63946");
        assertThat(svg).doesNotContain("#f3722c");

        // Faint guide grid is present.
        assertThat(svg).contains("stroke=\"#ddd\"");
        assertThat(svg).contains("stroke-dasharray=\"3 3\"");
    }

    @Test
    void render_handlesEmptyInputWithoutThrowing() {
        String svg = StrokeService.render("<svg></svg>");
        assertThat(svg).contains("</svg>");
        assertThat(count(svg, "<path")).isZero();
    }

    private static int count(String haystack, String needle) {
        int n = 0;
        int idx = 0;
        while ((idx = haystack.indexOf(needle, idx)) != -1) {
            n++;
            idx += needle.length();
        }
        return n;
    }
}
