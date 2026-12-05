package com.takoba.api.controller;

import com.takoba.api.dto.request.TranslateRequest;
import com.takoba.api.dto.response.TranslateResponse;
import com.takoba.api.service.TranslateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class TranslateController {

    private final TranslateService translateService;

    @PostMapping("/translate")
    public TranslateResponse translate(@Valid @RequestBody TranslateRequest req) {
        return new TranslateResponse(translateService.translate(req));
    }
}
