package com.sabaa.quiz.model;

public final class GameEnums {

    private GameEnums() {
    }

    public enum LanguageOption {
        FRENCH,
        ARABIC,
        ENGLISH
    }

    public enum LevelOption {
        CHILD,
        ADULT,
        MUSLIM_PRO,
        MUSLIM_PRO_MAX,
        MUSLIM_PRO_MAX_PLUS
    }

    public enum SessionStatus {
        WAITING,
        RUNNING,
        FINISHED
    }

    public enum AnswerMode {
        STANDARD,
        SPEED
    }

    public enum ScoringMode {
        TIME_BASED,
        FIXED
    }

    public enum QuestionSource {
        OPENAI,
        FALLBACK
    }
}
