package com.sabaa.quiz.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SessionModels {

    private SessionModels() {
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlayerState {
        private String id;
        private String name;
        private int score;
        private int comboCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QuizQuestion {
        private String id;
        private String content;
        private List<String> choices;
        private int correctAnswer;
        private int timerSeconds;
        private GameEnums.AnswerMode answerMode;
        private GameEnums.QuestionSource source;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlayerAnswer {
        private String playerId;
        private String questionId;
        private int selectedChoice;
        private long responseTimeMs;
        private Instant submittedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SessionState {
        private String id;
        private String hostId;
        private GameEnums.LanguageOption language;
        private GameEnums.LevelOption level;
        private int questionTimerSeconds;
        private GameEnums.ScoringMode scoringMode;
        private GameEnums.SessionStatus status;
        private int currentQuestionIndex;
        private List<QuizQuestion> questions;
        private Map<String, PlayerState> players;
        private Map<String, Map<String, PlayerAnswer>> answersByQuestion;
        private Set<String> scoredQuestionIds;
        private Set<String> revealedQuestionIds;
        private Instant openedAt;
        private Instant lastActivityAt;
        private Map<String, Instant> playerJoinedAt;
        private Instant currentQuestionStartedAt;
        private String generationModeUsed;
        private int openAiCallCount;
        private int estimatedPromptTokens;
        private int estimatedCompletionTokens;
        private int estimatedTotalTokens;

        public static SessionState create(
                String hostId,
                GameEnums.LanguageOption language,
                GameEnums.LevelOption level,
                int questionTimerSeconds,
                GameEnums.ScoringMode scoringMode,
                List<QuizQuestion> questions
        ) {
            return SessionState.builder()
                    .id(UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .hostId(hostId)
                    .language(language)
                    .level(level)
                    .questionTimerSeconds(questionTimerSeconds)
                    .scoringMode(scoringMode)
                    .status(GameEnums.SessionStatus.WAITING)
                    .currentQuestionIndex(-1)
                    .questions(new ArrayList<>(questions))
                    .players(new ConcurrentHashMap<>())
                    .answersByQuestion(new ConcurrentHashMap<>())
                    .scoredQuestionIds(ConcurrentHashMap.newKeySet())
                    .revealedQuestionIds(ConcurrentHashMap.newKeySet())
                    .openedAt(Instant.now())
                    .lastActivityAt(Instant.now())
                    .playerJoinedAt(new ConcurrentHashMap<>())
                    .generationModeUsed("FALLBACK_ONLY")
                    .openAiCallCount(0)
                    .estimatedPromptTokens(0)
                    .estimatedCompletionTokens(0)
                    .estimatedTotalTokens(0)
                    .build();
        }
    }
}
