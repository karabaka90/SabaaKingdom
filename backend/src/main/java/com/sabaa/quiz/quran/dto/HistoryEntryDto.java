package com.sabaa.quiz.quran.dto;

import java.time.Instant;
import java.util.UUID;

public record HistoryEntryDto(
        UUID sessionId,
        int surahNumber,
        String surahNameAr,
        int fromAyah,
        int toAyah,
        double recognitionScore,
        double similarityPercent,
        Instant completedAt
) {
}
