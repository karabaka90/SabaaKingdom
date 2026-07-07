package com.sabaa.quiz.quran.comparison;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.sabaa.quiz.quran.QuranProperties;
import org.springframework.stereotype.Service;

/**
 * Comparaison intelligente référence ↔ transcription Whisper.
 * <ul>
 *   <li>Tokenisation par mots après normalisation arabe.</li>
 *   <li>Alignement par programmation dynamique (coût insertion/suppression/substitution).</li>
 *   <li>Levenshtein au niveau mot pour distinguer erreur mineure vs incorrecte.</li>
 *   <li>Score global = moyenne pondérée similarité caractères (40 %) + mots (60 %).</li>
 * </ul>
 */
@Service
public class QuranTextComparator {

    private final ArabicTextNormalizer normalizer;
    private final QuranProperties properties;

    public QuranTextComparator(ArabicTextNormalizer normalizer, QuranProperties properties) {
        this.normalizer = normalizer;
        this.properties = properties;
    }

    public QuranComparisonResult compare(String reference, String recognized, boolean removeHarakat) {
        String refNorm = normalizer.normalize(reference, removeHarakat);
        String recNorm = normalizer.normalize(recognized, removeHarakat);

        double charSim = LevenshteinDistance.similarity(refNorm, recNorm);

        String[] refWords = tokenize(refNorm);
        String[] recWords = tokenize(recNorm);

        Alignment alignment = alignWords(refWords, recWords);
        List<String> missing = new ArrayList<>();
        List<String> incorrect = new ArrayList<>();
        List<String> extra = new ArrayList<>();
        List<WordHighlight> highlights = new ArrayList<>();

        int matched = 0;
        for (AlignmentStep step : alignment.steps) {
            switch (step.type) {
                case MATCH -> {
                    WordMatchStatus status = classifyWord(step.refWord, step.recWord);
                    highlights.add(new WordHighlight(
                            step.refWord != null ? step.refWord : step.recWord,
                            status,
                            step.refIndex,
                            step.recIndex
                    ));
                    if (status == WordMatchStatus.CORRECT || status == WordMatchStatus.MINOR) {
                        matched++;
                    }
                    if (status == WordMatchStatus.MINOR || status == WordMatchStatus.INCORRECT) {
                        incorrect.add(step.refWord);
                    }
                }
                case MISSING -> {
                    missing.add(step.refWord);
                    highlights.add(new WordHighlight(step.refWord, WordMatchStatus.MISSING, step.refIndex, -1));
                }
                case EXTRA -> {
                    extra.add(step.recWord);
                    highlights.add(new WordHighlight(step.recWord, WordMatchStatus.EXTRA, -1, step.recIndex));
                }
            }
        }

        double wordSim = refWords.length == 0 ? 1.0 : (double) matched / refWords.length;
        double recognitionScore = (charSim * 0.4) + (wordSim * 0.6);
        double similarityPercent = recognitionScore * 100.0;

        return new QuranComparisonResult(
                round(recognitionScore),
                round(similarityPercent),
                round(charSim),
                round(wordSim),
                List.copyOf(missing),
                List.copyOf(incorrect),
                List.copyOf(extra),
                List.copyOf(highlights)
        );
    }

    private WordMatchStatus classifyWord(String refWord, String recWord) {
        if (refWord == null || recWord == null) {
            return WordMatchStatus.INCORRECT;
        }
        if (refWord.equals(recWord)) {
            return WordMatchStatus.CORRECT;
        }
        int dist = LevenshteinDistance.distance(refWord, recWord);
        if (dist <= properties.getMinorWordDistance()) {
            return WordMatchStatus.MINOR;
        }
        return WordMatchStatus.INCORRECT;
    }

    private static String[] tokenize(String text) {
        if (text == null || text.isBlank()) {
            return new String[0];
        }
        return Arrays.stream(text.split("\\s+"))
                .filter(s -> !s.isBlank())
                .toArray(String[]::new);
    }

    private Alignment alignWords(String[] refWords, String[] recWords) {
        int n = refWords.length;
        int m = recWords.length;
        int[][] dp = new int[n + 1][m + 1];
        for (int i = 0; i <= n; i++) {
            dp[i][0] = i;
        }
        for (int j = 0; j <= m; j++) {
            dp[0][j] = j;
        }
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {
                int subCost = wordSubstitutionCost(refWords[i - 1], recWords[j - 1]);
                dp[i][j] = Math.min(
                        Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                        dp[i - 1][j - 1] + subCost
                );
            }
        }

        List<AlignmentStep> steps = new ArrayList<>();
        int i = n;
        int j = m;
        while (i > 0 || j > 0) {
            if (i > 0 && j > 0) {
                int subCost = wordSubstitutionCost(refWords[i - 1], recWords[j - 1]);
                if (dp[i][j] == dp[i - 1][j - 1] + subCost) {
                    steps.add(new AlignmentStep(
                            StepType.MATCH,
                            refWords[i - 1],
                            recWords[j - 1],
                            i - 1,
                            j - 1
                    ));
                    i--;
                    j--;
                    continue;
                }
            }
            if (i > 0 && dp[i][j] == dp[i - 1][j] + 1) {
                steps.add(new AlignmentStep(StepType.MISSING, refWords[i - 1], null, i - 1, -1));
                i--;
            } else if (j > 0) {
                steps.add(new AlignmentStep(StepType.EXTRA, null, recWords[j - 1], -1, j - 1));
                j--;
            }
        }
        java.util.Collections.reverse(steps);
        return new Alignment(steps);
    }

    private int wordSubstitutionCost(String a, String b) {
        if (a.equals(b)) {
            return 0;
        }
        int dist = LevenshteinDistance.distance(a, b);
        return dist <= properties.getMinorWordDistance() ? 0 : 1;
    }

    private static double round(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }

    private enum StepType { MATCH, MISSING, EXTRA }

    private record AlignmentStep(
            StepType type,
            String refWord,
            String recWord,
            int refIndex,
            int recIndex
    ) {
    }

    private record Alignment(List<AlignmentStep> steps) {
    }
}
