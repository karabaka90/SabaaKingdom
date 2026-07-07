package com.sabaa.quiz.quran.dto;

import java.util.List;

public record UserProgressDto(
        int totalSessions,
        int totalVersesPracticed,
        int versesMastered,
        double averageScore,
        int currentStreakDays,
        List<VerseProgressDto> verses
) {
}
