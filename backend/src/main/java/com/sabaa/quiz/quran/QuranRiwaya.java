package com.sabaa.quiz.quran;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;

public final class QuranRiwaya {

    public static final String HAFS = "HAFS";
    public static final String QALUN = "QALUN";
    public static final String WARSH = "WARSH";

    public static final List<String> ALL = List.of(HAFS, QALUN, WARSH);

    private QuranRiwaya() {
    }

    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return QALUN;
        }
        String v = raw.trim().toUpperCase(Locale.ROOT);
        return switch (v) {
            case "HAFS" -> HAFS;
            case "WARSH", "WARCH" -> WARSH;
            case "QALUN", "QALOON" -> QALUN;
            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Riwaya invalide. Utilise HAFS, QALUN ou WARSH."
            );
        };
    }

    public static boolean isSupported(String raw) {
        if (raw == null || raw.isBlank()) {
            return false;
        }
        String v = raw.trim().toUpperCase(Locale.ROOT);
        return ALL.contains(v) || "QALOON".equals(v) || "WARCH".equals(v);
    }
}
