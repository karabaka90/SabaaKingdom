package com.sabaa.quiz.quran.comparison;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LevenshteinDistanceTest {

    @Test
    void identicalStringsZeroDistance() {
        assertEquals(0, LevenshteinDistance.distance("الله", "الله"));
    }

    @Test
    void similarityIsOneForIdentical() {
        assertEquals(1.0, LevenshteinDistance.similarity("abc", "abc"));
    }
}
