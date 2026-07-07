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
        /** ID {@code generated_questions.id} lorsque la question est issue de la banque ; sinon null. */
        private Long bankQuestionId;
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
        /** If true, players cannot submit or change answers after the question timer ends (until reveal). */
        private boolean lockChoiceAfterTimerEnds;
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
        /** Horodatage du clic « démarrer » (1ʳᵉ génération de questions). */
        private Instant questionGenerationStartedAt;
        /** Délai serveur (ms) entre ce clic et l'envoi WebSocket de la 1ʳᵉ question. */
        private Integer generationToFirstQuestionMs;
        /** Compte facturation (crédits / quota) — renseigné à la création. */
        private String billingAccountId;
        /** Nombre de questions prévu (lobby) ; les entrées de {@link #questions} sont générées au premier « démarrer ». */
        private int plannedQuestionCount;

        public static SessionState create(
                String hostId,
                String billingAccountId,
                GameEnums.LanguageOption language,
                GameEnums.LevelOption level,
                int questionTimerSeconds,
                GameEnums.ScoringMode scoringMode,
                boolean lockChoiceAfterTimerEnds,
                int plannedQuestionCount
        ) {
            return SessionState.builder()
                    .id(UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .hostId(hostId)
                    .billingAccountId(billingAccountId)
                    .language(language)
                    .level(level)
                    .questionTimerSeconds(questionTimerSeconds)
                    .scoringMode(scoringMode)
                    .lockChoiceAfterTimerEnds(lockChoiceAfterTimerEnds)
                    .status(GameEnums.SessionStatus.WAITING)
                    .currentQuestionIndex(-1)
                    .plannedQuestionCount(plannedQuestionCount)
                    .questions(new ArrayList<>())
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
