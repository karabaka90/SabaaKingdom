package com.sabaa.quiz.quran.comparison;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * Normalise le texte arabe pour une comparaison tolérante aux variations d'écriture.
 * <ul>
 *   <li>NFKC : unifie les formes Unicode composées (ex. ligatures, chiffres).</li>
 *   <li>Suppression des harakat : la récitation orale ne porte pas les voyelles courtes.</li>
 *   <li>Unification des hamza/alef : أ إ آ ٱ → ا.</li>
 *   <li>Ta marbuta → ha : convention fréquente en NLP arabe.</li>
 *   <li>Suppression du tatweel et de la ponctuation optionnelle.</li>
 * </ul>
 */
@Component
public class ArabicTextNormalizer {

    private static final Pattern HARAKAT = Pattern.compile("[\\u064B-\\u065F\\u0670]");
    private static final Pattern TATWEEL = Pattern.compile("\\u0640");
    private static final Pattern OPTIONAL_PUNCT = Pattern.compile("[\\p{P}\\p{S}،؛؟!\"'«»\\[\\]{}()]");
    private static final Pattern MULTI_SPACE = Pattern.compile("\\s+");

    public String normalize(String input, boolean removeHarakat) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String text = Normalizer.normalize(input, Normalizer.Form.NFKC);
        if (removeHarakat) {
            text = HARAKAT.matcher(text).replaceAll("");
        }
        text = TATWEEL.matcher(text).replaceAll("");
        text = unifyAlef(text);
        text = text.replace('ى', 'ي');
        text = text.replace('ة', 'ه');
        text = text.replace('ؤ', 'و');
        text = text.replace('ئ', 'ي');
        text = OPTIONAL_PUNCT.matcher(text).replaceAll(" ");
        text = MULTI_SPACE.matcher(text).replaceAll(" ").trim();
        return text;
    }

    private static String unifyAlef(String text) {
        return text
                .replace('أ', 'ا')
                .replace('إ', 'ا')
                .replace('آ', 'ا')
                .replace('ٱ', 'ا')
                .replace('ٰ', 'ا');
    }
}
