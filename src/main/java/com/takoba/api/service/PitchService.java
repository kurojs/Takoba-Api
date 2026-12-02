package com.takoba.api.service;

import com.takoba.api.dto.response.PitchItemDto;
import com.takoba.api.model.PitchAccent;
import com.takoba.api.repository.PitchAccentRepository;
import com.takoba.api.service.text.MoraSplitter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PitchService {

    private final PitchAccentRepository pitchAccentRepository;

    @Transactional(readOnly = true)
    public List<PitchItemDto> pitchFor(String kanji, String kana) {
        if (kana == null || kana.isBlank()) {
            return null;
        }

        Optional<PitchAccent> accent = Optional.empty();
        if (kanji != null && !kanji.isBlank()) {
            accent = pitchAccentRepository.findFirstByWordAndReadingOrderByIdAsc(kanji, kana);
        }
        if (accent.isEmpty()) {
            accent = pitchAccentRepository.findFirstByWordAndReadingOrderByIdAsc(kana, kana);
        }

        return accent.map(pa -> buildSegments(kana, pa.getDownstep())).orElse(null);
    }

    List<PitchItemDto> buildSegments(String kana, int downstep) {
        List<String> moras = MoraSplitter.split(kana);
        int n = moras.size();
        if (n == 0 || downstep < 0 || downstep > n) {
            return null;
        }

        List<PitchItemDto> segments = new ArrayList<>();
        StringBuilder currentPart = new StringBuilder();
        boolean currentHigh = isHigh(0, downstep);

        for (int i = 0; i < n; i++) {
            boolean high = isHigh(i, downstep);
            if (i > 0 && high != currentHigh) {
                segments.add(new PitchItemDto(currentPart.toString(), currentHigh));
                currentPart.setLength(0);
                currentHigh = high;
            }
            currentPart.append(moras.get(i));
        }
        segments.add(new PitchItemDto(currentPart.toString(), currentHigh));
        return segments;
    }

    private boolean isHigh(int index, int downstep) {
        if (downstep == 0) {
            return index > 0;
        }
        if (downstep == 1) {
            return index == 0;
        }
        return index >= 1 && index < downstep;
    }
}
