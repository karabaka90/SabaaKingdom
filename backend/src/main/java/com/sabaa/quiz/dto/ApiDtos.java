package com.sabaa.quiz.dto;

import com.sabaa.quiz.model.GameEnums;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
    }

    @Data
    public static class UpdateSessionPreferencesRequest {
        @NotBlank
        private String hostId;
        private Boolean lockChoiceAfterTimerEnds;
        /** When true, TIME_BASED scoring; when false, FIXED (10 pts per correct answer). */
        private Boolean useSpeedScoring;
        @Min(5)
        @Max(20)
        private Integer timerSeconds;
        /** 10 ou 20 questions prévues (lobby uniquement ; génération au démarrage). */
        private Integer questionCount;
        /** Langue des questions (modifiable en lobby avant le début). */
        private GameEnums.LanguageOption language;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SessionLobbySnapshot {
        private String sessionId;
        private GameEnums.SessionStatus status;
        private boolean lockChoiceAfterTimerEnds;
        private boolean useSpeedScoring;
        private int timerSeconds;
        /** Taille réelle des questions si déjà générées, sinon nombre prévu (lobby). */
        private int questionCount;
        private GameEnums.LanguageOption language;
        private List<PlayerView> leaderboard;
        private Instant serverTime;
        /** Question en cours si la partie a démarré (récupération si événement WS manqué). */
        private QuestionView currentQuestion;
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
        /** ID en base (banque) pour signalements / ajustements par les connaisseurs ; null si hors banque. */
        private Long bankQuestionId;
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
        private Boolean lockChoiceAfterTimerEnds;
        private Boolean useSpeedScoring;
        private Integer timerSeconds;
        private Integer questionCount;
        private GameEnums.LanguageOption language;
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
        /** Secondes entre le clic « démarrer » et l'envoi de la 1ʳᵉ question (côté serveur). */
        private Double generationToFirstQuestionSeconds;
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
        private String billingMode;
        private boolean paymentFlowEnabled;
        private long unreadClaims;
        private List<ClaimView> claims;
        /** Signalements sur questions de la banque (generated_questions). */
        private long unreadQuestionReports;
        private List<QuestionReportDashboardView> questionReports;
        private QuranSettingsView quranSettings;
        /** Nombre total de questions dans generated_questions. */
        private long generatedQuestionBankCount;
        private BankLoadResultView lastBankLoad;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BankLoadResultView {
        private int questionsPerLanguage;
        private int questionsRequestedTotal;
        private int questionsAccepted;
        private int openAiCalls;
        private int estimatedTotalTokens;
        private double estimatedQuotaUsd;
        private long durationMs;
        private List<String> batchErrors;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LoadQuestionBankRequest {
        /** Défaut : 50 questions par langue (10 par niveau × 5 niveaux). */
        private Integer questionsPerLanguage;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QuranSettingsView {
        private boolean enabled;
        private String riwaya;
        private int dailyLimitGuest;
        private int dailyLimitSimpleUser;
        private int dailyLimitSchool;
        private int maxVersesPerSession;
        private int maxRecordingSeconds;
    }

    @Data
    public static class UpdateQuranSettingsRequest {
        private Integer dailyLimitGuest;
        private Integer dailyLimitSimpleUser;
        private Integer dailyLimitSchool;
        private Integer maxVersesPerSession;
        private Integer maxRecordingSeconds;
    }

    @Data
    public static class UpdateGenerationModeRequest {
        @NotBlank
        private String mode;
    }

    @Data
    public static class UpdateBillingModeRequest {
        @NotBlank
        private String mode;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ClaimView {
        private String id;
        private String sessionId;
        private String playerId;
        private String playerName;
        private String questionId;
        private String questionText;
        private String userSelectedAnswer;
        private String siteCorrectAnswer;
        private List<String> otherChoices;
        private String message;
        private boolean read;
        private Instant createdAt;
    }

    @Data
    public static class SubmitClaimRequest {
        @NotBlank
        private String sessionId;
        @NotBlank
        private String playerId;
        @NotBlank
        private String playerName;
        @NotBlank
        private String questionId;
        @NotBlank
        private String questionText;
        @NotBlank
        private String userSelectedAnswer;
        @NotBlank
        private String siteCorrectAnswer;
        @NotNull
        @Size(max = 3)
        private List<String> otherChoices;
        @NotBlank
        @Size(max = 160)
        private String message;
    }

    @Data
    public static class MarkClaimReadRequest {
        @NotBlank
        private String claimId;
    }

    @Data
    public static class SubmitQuestionReportRequest {
        /** Optionnel : doit correspondre a l'ID dans l'URL si fourni. */
        private Long questionId;

        @NotBlank
        @Email
        @Size(max = 320)
        private String reporterEmail;

        @NotBlank
        @Size(max = 4000)
        private String reportText;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QuestionReportView {
        private Long id;
        private Long questionId;
        private String reportText;
        private Instant createdAt;
        private String reporterEmail;
        private boolean readByAdmin;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QuestionReportDashboardView {
        private Long id;
        private Long questionId;
        private String reportText;
        private String reporterEmail;
        private Instant createdAt;
        private boolean readByAdmin;
        private String questionTextPreview;
        private boolean reported;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GeneratedQuestionDetailView {
        private Long id;
        private String bucket;
        private String questionText;
        private List<String> choices;
        private int correctIndex;
        private boolean reported;
    }

    @Data
    public static class CorrectGeneratedQuestionRequest {
        @NotBlank
        @Size(max = 4000)
        private String questionText;

        @NotNull
        @Size(min = 4, max = 4)
        private List<String> choices;

        @NotNull
        @Min(0)
        @Max(3)
        private Integer correctIndex;
    }
}
