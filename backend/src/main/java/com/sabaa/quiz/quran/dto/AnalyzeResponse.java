package com.sabaa.quiz.quran.dto;

import com.sabaa.quiz.quran.comparison.WordMatchStatus;

import java.util.List;
import java.util.UUID;

public record AnalyzeResponse(
        UUID sessionId,
        String recognizedText,
        String referenceText,
        double recognitionScore,
        double similarityPercent,
        double characterSimilarity,
        double wordSimilarity,
        List<String> missingWords,
        List<String> incorrectWords,
        List<String> extraWords,
        List<WordHighlightDto> highlights
) {
    public record WordHighlightDto(String word, WordMatchStatus status) {
    }
}
