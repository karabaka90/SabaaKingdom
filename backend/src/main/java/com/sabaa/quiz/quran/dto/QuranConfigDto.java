package com.sabaa.quiz.quran.dto;

import java.util.List;

public record QuranConfigDto(
        int maxRecordingSeconds,
        int maxVersesPerSession,
        List<String> riwayas,
        String defaultRiwaya
) {
}
