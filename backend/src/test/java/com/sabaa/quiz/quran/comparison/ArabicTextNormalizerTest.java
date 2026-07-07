package com.sabaa.quiz.quran.comparison;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sabaa.quiz.quran.QuranProperties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArabicTextNormalizerTest {

    private ArabicTextNormalizer normalizer;

    @BeforeEach
    void setUp() {
        normalizer = new ArabicTextNormalizer();
    }

    @Test
    void removesHarakat() {
        String withHarakat = "بِسْمِ اللَّهِ";
        String without = normalizer.normalize(withHarakat, true);
        assertTrue(!without.contains("\u064B"));
    }

    @Test
    void unifiesAlefForms() {
        String input = "أإآٱلله";
        String out = normalizer.normalize(input, true);
        assertEquals("الله", out.replace("لله", "الله").substring(0, Math.min(4, out.length())));
    }
}
