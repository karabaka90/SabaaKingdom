package com.sabaa.quiz.quran.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record StartSessionRequest(
        @NotNull @Min(1) Integer surahNumber,
        @NotNull @Min(1) Integer fromAyah,
        @NotNull @Min(1) Integer toAyah,
        Boolean removeHarakat,
        String riwaya
) {
}
