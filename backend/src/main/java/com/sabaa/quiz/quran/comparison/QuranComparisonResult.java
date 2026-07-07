package com.sabaa.quiz.quran.comparison;

import java.util.List;

public record QuranComparisonResult(
        double recognitionScore,
        double similarityPercent,
        double characterSimilarity,
        double wordSimilarity,
        List<String> missingWords,
        List<String> incorrectWords,
        List<String> extraWords,
        List<WordHighlight> highlights
) {
}
