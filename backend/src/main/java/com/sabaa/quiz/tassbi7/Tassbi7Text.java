package com.sabaa.quiz.tassbi7;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.HexFormat;
import java.util.Set;
import java.util.regex.Pattern;

/** Nettoyage des textes saisis (pseudo, nom de groupe) et utilitaires de hachage. */
public final class Tassbi7Text {

    /** Identifiants de dhikr acceptés pour la synchronisation (catalogue statique, miroir du front). */
    public static final Set<String> DHIKR_IDS = Set.of(
            "subhan-allah",
            "alhamdulillah",
            "allahu-akbar",
            "astaghfirullah",
            "la-ilaha-illallah",
            "la-hawla",
            "subhan-allah-wa-bihamdih",
            "subhan-allah-al-azim",
            "subhan-allah-bihamdih-al-azim",
            "astaghfirullah-wa-atubu",
            "salat-nabi"
    );

    private static final Pattern DISALLOWED = Pattern.compile("[^\\p{L}\\p{M}\\p{N} ._'’-]");
    private static final Pattern SPACES = Pattern.compile("\\s+");

    private Tassbi7Text() {
    }

    /** Conserve lettres (toutes langues), chiffres, espace et ponctuation douce ; supprime le reste (anti-XSS, anti-injection). */
    public static String sanitize(String raw, int maxLen, String fallback) {
        if (raw == null) {
            return fallback;
        }
        String s = Normalizer.normalize(raw, Normalizer.Form.NFKC);
        s = DISALLOWED.matcher(s).replaceAll("");
        s = SPACES.matcher(s).replaceAll(" ").trim();
        if (s.length() > maxLen) {
            s = s.substring(0, maxLen).trim();
        }
        return s.isEmpty() ? fallback : s;
    }

    public static String sha256Hex(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
