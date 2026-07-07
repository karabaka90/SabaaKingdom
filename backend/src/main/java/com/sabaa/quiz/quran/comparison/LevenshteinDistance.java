package com.sabaa.quiz.quran.comparison;

import java.util.ArrayList;
import java.util.List;

/**
 * Distance de Levenshtein sur les points de code Unicode.
 * Mesure la similarité caractère par caractère — utile pour fautes de prononciation
 * légères ou reconnaissance imparfaite de Whisper.
 */
public final class LevenshteinDistance {

    private LevenshteinDistance() {
    }

    public static int distance(String a, String b) {
        if (a == null) {
            a = "";
        }
        if (b == null) {
            b = "";
        }
        int[] prev = new int[b.length() + 1];
        int[] curr = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            curr[0] = i;
            int ca = a.codePointAt(i - 1);
            for (int j = 1; j <= b.length(); j++) {
                int cost = ca == b.codePointAt(j - 1) ? 0 : 1;
                curr[j] = Math.min(
                        Math.min(curr[j - 1] + 1, prev[j] + 1),
                        prev[j - 1] + cost
                );
            }
            int[] swap = prev;
            prev = curr;
            curr = swap;
        }
        return prev[b.length()];
    }

    public static double similarity(String a, String b) {
        int max = Math.max(a.length(), b.length());
        if (max == 0) {
            return 1.0;
        }
        return 1.0 - ((double) distance(a, b) / max);
    }
}
