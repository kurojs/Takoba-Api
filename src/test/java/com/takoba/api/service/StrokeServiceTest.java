package com.takoba.api.service;

import com.takoba.api.config.AppProperties;
import com.takoba.api.service.exception.ResourceNotFoundException;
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

    @Test
    void svgFor_readsHexPaddedFileAndThrowsWhenMissing() throws Exception {
        Path kanjivgDir = Files.createDirectory(tempDir.resolve("kanjivg"));
        Files.writeString(kanjivgDir.resolve("06c34.svg"), "<svg>water</svg>");

        AppProperties props = mock(AppProperties.class);
        when(props.dataDir()).thenReturn(tempDir);

        StrokeService service = new StrokeService(props);

        assertThat(service.svgFor("水")).isEqualTo("<svg>water</svg>");
        assertThatThrownBy(() -> service.svgFor("龍"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
