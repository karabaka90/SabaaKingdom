package com.sabaa.quiz.quran.dto;

public record VerseDto(
        int surahNumber,
        int ayahNumber,
        String textUthmani,
        String textSimple
) {
}
