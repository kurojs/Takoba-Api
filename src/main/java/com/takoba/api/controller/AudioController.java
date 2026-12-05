package com.takoba.api.controller;

import com.takoba.api.service.AudioService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AudioController {

    private static final MediaType AUDIO_MPEG = MediaType.parseMediaType("audio/mpeg");

    private final AudioService audioService;

    @GetMapping(value = "/audio/word", produces = "audio/mpeg")
    public ResponseEntity<byte[]> word(
            @RequestParam(defaultValue = "")
            @Size(max = 50, message = "kanji cannot exceed 50 characters")
            String kanji,
            @RequestParam
            @NotBlank(message = "kana cannot be blank")
            @Size(max = 50, message = "kana cannot exceed 50 characters")
            String kana
    ) {
        byte[] audio = audioService.audioFor(kanji, kana);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePublic())
                .contentType(AUDIO_MPEG)
                .body(audio);
    }
}
