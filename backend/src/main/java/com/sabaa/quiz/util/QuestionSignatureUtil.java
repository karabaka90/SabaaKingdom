package com.sabaa.quiz.util;

import java.text.Normalizer;

/**
 * Empreinte texte alignée sur la génération des questions (banque {@code generated_questions}).
 */
public final class QuestionSignatureUtil {

    private QuestionSignatureUtil() {
    }

    public static String signatureOf(String question) {
        if (question == null) {
            return "";
        }
        String q = question.toLowerCase()
                .replaceFirst("^question\\s*\\d+\\s*:\\s*", "")
                .replaceFirst("^سؤال\\s*\\d+\\s*:\\s*", "")
                .trim();
        q = Normalizer.normalize(q, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        q = q.replaceAll("[^\\p{L}\\p{Nd}\\s]", " ").replaceAll("\\s+", " ").trim();
        return q;
    }
}
