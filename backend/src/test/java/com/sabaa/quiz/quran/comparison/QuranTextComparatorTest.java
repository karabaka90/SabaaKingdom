package com.sabaa.quiz.quran.comparison;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sabaa.quiz.quran.QuranProperties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuranTextComparatorTest {

    private QuranTextComparator comparator;

    @BeforeEach
    void setUp() {
        QuranProperties properties = new QuranProperties();
        properties.setMinorWordDistance(2);
        comparator = new QuranTextComparator(new ArabicTextNormalizer(), properties);
    }

    @Test
    void exactMatchScoresHighly() {
        String verse = "قُلْ هُوَ ٱللَّهُ أَحَدٌ";
        QuranComparisonResult result = comparator.compare(verse, verse, true);
        assertTrue(result.recognitionScore() >= 0.95);
        assertEquals(0, result.missingWords().size());
    }

    @Test
    void detectsMissingWord() {
        String reference = "قُلْ هُوَ ٱللَّهُ أَحَدٌ";
        String recognized = "قُلْ هُوَ أَحَدٌ";
        QuranComparisonResult result = comparator.compare(reference, recognized, true);
        assertTrue(result.missingWords().size() >= 1);
        assertTrue(result.recognitionScore() < 1.0);
    }

    @Test
    void minorTypoIsNotFullIncorrect() {
        QuranComparisonResult result = comparator.compare("الرحمن", "الرحمان", true);
        assertTrue(result.highlights().stream()
                .anyMatch(h -> h.status() == WordMatchStatus.MINOR || h.status() == WordMatchStatus.CORRECT));
    }
}
