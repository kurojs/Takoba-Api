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
        assertThat(svg).contains("class=\"tofu-s\"");
        assertThat(svg).contains("#e63946");

        assertThatThrownBy(() -> service.svgFor("龍"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void render_coloursEveryStrokeAndDropsBlack() {
        String svg = StrokeService.render(RAW_KANJIVG);

        // One animation class per stroke, no leftover black stroke colour from KanjiVG.
        assertThat(count(svg, "class=\"tofu-s\"")).isEqualTo(2);
        assertThat(count(svg, "pathLength=\"1\"")).isEqualTo(2);
        assertThat(svg).doesNotContain("#000000");

        // Palette cycles per stroke.
        assertThat(svg).contains("stroke=\"#e63946\"");
        assertThat(svg).contains("stroke=\"#f3722c\"");
    }

    @Test
    void render_addsAnimatedStyleAndNumberedBadges() {
        String svg = StrokeService.render(RAW_KANJIVG);

        // Draw-in animation lives in CSS so static renderers fall back to solid strokes.
        assertThat(svg).contains("@keyframes tofu-draw");
        assertThat(svg).contains("animation-delay:0ms");
        assertThat(svg).contains("animation-delay:300ms");

        // A badge and a label per stroke, reusing the KanjiVG anchor positions.
        assertThat(count(svg, "<circle")).isEqualTo(2);
        assertThat(svg).contains("cx=\"12\" cy=\"12\"");
        assertThat(svg).contains("cx=\"80\" cy=\"20\"");
        assertThat(svg).contains(">1</text>");
        assertThat(svg).contains(">2</text>");
    }

    @Test
    void render_handlesEmptyInputWithoutThrowing() {
        String svg = StrokeService.render("<svg></svg>");
        assertThat(svg).contains("</svg>");
        assertThat(count(svg, "class=\"tofu-s\"")).isZero();
    }

    private static int count(String haystack, String needle) {
        int count = 0;
        int idx = 0;
        while ((idx = haystack.indexOf(needle, idx)) != -1) {
            count++;
            idx += needle.length();
        }
        return count;
    }
}
