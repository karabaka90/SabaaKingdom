package com.sabaa.quiz.quran.comparison;

public record WordHighlight(
        String word,
        WordMatchStatus status,
        int referenceIndex,
        int recognizedIndex
) {
}
