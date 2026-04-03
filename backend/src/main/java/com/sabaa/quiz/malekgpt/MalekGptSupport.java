package com.sabaa.quiz.malekgpt;

public final class MalekGptSupport {
    private MalekGptSupport() {}

    public static boolean hasUsableOpenAiKey(String raw) {
        if (raw == null) {
            return false;
        }
        String k = raw.trim();
        if (k.isEmpty()) {
            return false;
        }
        return !"dev-local-placeholder".equalsIgnoreCase(k);
    }
}
