package com.sabaa.quiz.dto;

import com.sabaa.quiz.model.GameEnums;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

public final class ApiDtos {

    private ApiDtos() {
    }

    @Data
    public static class CreateSessionRequest {
        @NotBlank
        private String hostName;
        private String accountId;
        @NotNull
        private GameEnums.LanguageOption language;
        @NotNull
        private GameEnums.LevelOption level;
        @NotNull
        @Min(5)
        @Max(20)
        private Integer timerSeconds;
        @NotNull
        private Boolean useSpeedScoring;
    }

    @Data
    public static class JoinSessionRequest {
        @NotBlank
        private String firstName;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SessionJoinResponse {
        private String sessionId;
        private String playerId;
        private boolean host;
        private GameEnums.SessionStatus status;
        private GameEnums.LevelOption level;
        private int sessionPriceCents;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlayerView {
        private String id;
        private String name;
        private int score;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QuestionView {
        private String id;
        private String question;
        private List<String> choices;
        private int timerSeconds;
        private GameEnums.AnswerMode answerMode;
        private GameEnums.QuestionSource source;
        private int index;
        private int total;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnswerResultView {
        private String playerId;
        private String playerName;
        private Integer selectedChoice;
        private boolean correct;
        private int pointsAwarded;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SessionEvent {
        private String type;
        private String sessionId;
        private GameEnums.SessionStatus status;
        private List<PlayerView> leaderboard;
        private QuestionView question;
        private Integer correctAnswer;
        private List<AnswerResultView> answerResults;
        private String message;
        private Instant serverTime;
    }

    @Data
    public static class NextQuestionCommand {
        private String sessionId;
        private String hostId;
    }

    @Data
    public static class SubmitAnswerCommand {
        private String sessionId;
        private String playerId;
        private String questionId;
        private int selectedChoice;
        private long responseTimeMs;
    }

    @Data
    public static class RemovePlayerCommand {
        private String sessionId;
        private String hostId;
        private String playerId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DayCountView {
        private String day;
        private int count;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlayerAnswerStatsView {
        private String playerId;
        private String playerName;
        private int correctAnswers;
        private int wrongAnswers;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SessionDashboardView {
        private String sessionId;
        private String status;
        private String language;
        private String level;
        private Instant openedAt;
        private String generationModeUsed;
        private int openAiCallCount;
        private int estimatedPromptTokens;
        private int estimatedCompletionTokens;
        private int estimatedTotalTokens;
        private double estimatedQuotaUsd;
        private int totalPlayers;
        private int totalAnswers;
        private int totalCorrect;
        private int totalWrong;
        private List<PlayerAnswerStatsView> players;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DashboardResponse {
        private int totalSessions;
        private int openSessions;
        private int finishedSessions;
        private int totalDistinctPlayers;
        private boolean openAiConfigured;
        private String questionSource;
        private double avgPlayersPerSession;
        private int totalAnswers;
        private int totalCorrectAnswers;
        private int totalWrongAnswers;
        private List<DayCountView> sessionsByWeekday;
        private List<DayCountView> joinsByWeekday;
        private List<SessionDashboardView> sessions;
        private String generationMode;
    }

    @Data
    public static class UpdateGenerationModeRequest {
        @NotBlank
        private String mode;
    }
}
