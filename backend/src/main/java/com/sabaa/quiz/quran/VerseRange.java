package com.sabaa.quiz.quran;

import com.sabaa.quiz.quran.entity.QuranVerseEntity;

import java.util.List;

public record VerseRange(
        QuranVerseEntity firstVerse,
        List<QuranVerseEntity> verses,
        int fromAyah,
        int toAyah,
        String combinedText
) {
}
