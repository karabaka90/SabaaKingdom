package com.sabaa.quiz.quran.dto;

public record SurahDto(
        int number,
        String nameAr,
        String nameEn,
        String nameFr,
        int verseCount,
        String revelationType,
        String riwaya
) {
}
