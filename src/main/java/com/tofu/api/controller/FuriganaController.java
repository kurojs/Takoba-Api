package com.tofu.api.controller;

import com.tofu.api.dto.request.FuriganaRequest;
import com.tofu.api.dto.response.FuriganaResponse;
import com.tofu.api.service.FuriganaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class FuriganaController {

    private final FuriganaService furiganaService;

    @PostMapping("/furigana")
    public FuriganaResponse furigana(@Valid @RequestBody FuriganaRequest req) {
        return new FuriganaResponse(furiganaService.toFurigana(req.text()));
    }
}
