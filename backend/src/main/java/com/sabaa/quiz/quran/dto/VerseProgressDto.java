package com.sabaa.quiz.quran.dto;

import java.time.Instant;

public record VerseProgressDto(
        int surahNumber,
        int ayahNumber,
        double bestScore,
        double lastScore,
        int attemptCount,
        boolean mastered,
        Instant lastAttemptAt
) {
}
