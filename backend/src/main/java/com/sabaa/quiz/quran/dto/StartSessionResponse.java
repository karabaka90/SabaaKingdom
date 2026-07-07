package com.sabaa.quiz.quran.dto;

import java.util.UUID;

public record StartSessionResponse(
        UUID sessionId,
        int surahNumber,
        int fromAyah,
        int toAyah,
        String surahNameAr,
        String verseText,
        boolean removeHarakat,
        String riwaya
) {
}
