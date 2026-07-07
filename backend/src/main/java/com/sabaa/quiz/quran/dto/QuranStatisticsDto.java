package com.sabaa.quiz.quran.dto;

public record QuranStatisticsDto(
        int totalSessions,
        int totalVersesPracticed,
        int versesMastered,
        double averageScore,
        double bestScore,
        int currentStreakDays,
        int sessionsThisWeek
) {
}
