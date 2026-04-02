package com.sabaa.quiz.service;

import com.sabaa.quiz.dto.ApiDtos;
import com.sabaa.quiz.model.GameEnums;
import com.sabaa.quiz.model.SessionModels.PlayerAnswer;
import com.sabaa.quiz.model.SessionModels.PlayerState;
import com.sabaa.quiz.model.SessionModels.QuizQuestion;
import com.sabaa.quiz.model.SessionModels.SessionState;
import com.sabaa.quiz.store.InMemorySessionStore;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class QuizService {

    private final InMemorySessionStore sessionStore;
    private final AiQuestionService aiQuestionService;
    private final DashboardPersistenceService dashboardPersistenceService;
    private final BillingService billingService;
    private final SimpMessagingTemplate messagingTemplate;

    public QuizService(
            InMemorySessionStore sessionStore,
            AiQuestionService aiQuestionService,
            DashboardPersistenceService dashboardPersistenceService,
            BillingService billingService,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.sessionStore = sessionStore;
        this.aiQuestionService = aiQuestionService;
        this.dashboardPersistenceService = dashboardPersistenceService;
        this.billingService = billingService;
        this.messagingTemplate = messagingTemplate;
    }

    public ApiDtos.SessionJoinResponse createSession(ApiDtos.CreateSessionRequest request) {
        String hostId = UUID.randomUUID().toString();
        boolean useOpenAi = aiQuestionService.getGenerationMode() == AiQuestionService.GenerationMode.OPENAI;
        String billingAccountId = resolveBillingAccountId(request);
        billingService.assertSessionAllowed(billingAccountId, useOpenAi);
        AiQuestionService.GenerationReport report = aiQuestionService.generateTenQuestionsReport(request.getLanguage(), request.getLevel());
        List<QuizQuestion> questions = report.questions();
        int timer = request.getTimerSeconds() == null ? 10 : request.getTimerSeconds();
        GameEnums.ScoringMode scoringMode = Boolean.TRUE.equals(request.getUseSpeedScoring())
                ? GameEnums.ScoringMode.TIME_BASED
                : GameEnums.ScoringMode.FIXED;
        for (QuizQuestion q : questions) {
            q.setTimerSeconds(timer);
        }
        SessionState session = SessionState.create(hostId, request.getLanguage(), request.getLevel(), timer, scoringMode, questions);
        session.setGenerationModeUsed(report.modeUsed().name());
        session.setOpenAiCallCount(report.openAiCalls());
        session.setEstimatedPromptTokens(report.estimatedPromptTokens());
        session.setEstimatedCompletionTokens(report.estimatedCompletionTokens());
        session.setEstimatedTotalTokens(report.estimatedTotalTokens());
        session.getPlayers().put(hostId, PlayerState.builder().id(hostId).name(request.getHostName()).score(0).comboCount(0).build());
        session.getPlayerJoinedAt().put(hostId, Instant.now());
        session.setLastActivityAt(Instant.now());
        sessionStore.save(session);
        billingService.consumeForSession(billingAccountId, useOpenAi);
        dashboardPersistenceService.upsertFromSession(session);
        broadcastLobby(session, "Session créée");
        return ApiDtos.SessionJoinResponse.builder()
                .sessionId(session.getId())
                .playerId(hostId)
                .host(true)
                .status(session.getStatus())
                .level(session.getLevel())
                .sessionPriceCents(priceForLevel(session.getLevel()))
                .build();
    }

    public ApiDtos.SessionJoinResponse joinSession(String sessionId, ApiDtos.JoinSessionRequest request) {
        SessionState session = get(sessionId);
        String playerId = UUID.randomUUID().toString();
        session.getPlayers().put(playerId, PlayerState.builder().id(playerId).name(request.getFirstName()).score(0).comboCount(0).build());
        session.getPlayerJoinedAt().put(playerId, Instant.now());
        session.setLastActivityAt(Instant.now());
        dashboardPersistenceService.upsertFromSession(session);
        broadcastLobby(session, request.getFirstName() + " a rejoint");
        return ApiDtos.SessionJoinResponse.builder()
                .sessionId(session.getId())
                .playerId(playerId)
                .host(false)
                .status(session.getStatus())
                .level(session.getLevel())
                .sessionPriceCents(priceForLevel(session.getLevel()))
                .build();
    }

    public void nextQuestion(ApiDtos.NextQuestionCommand command) {
        SessionState session = get(command.getSessionId());
        if (!session.getHostId().equals(command.getHostId())) {
            throw new IllegalArgumentException("Only host can progress");
        }
        if (session.getCurrentQuestionIndex() >= 0) {
            QuizQuestion current = session.getQuestions().get(session.getCurrentQuestionIndex());
            if (!session.getRevealedQuestionIds().contains(current.getId())) {
                throw new IllegalArgumentException("Reveal current question before moving next");
            }
        }
        int next = session.getCurrentQuestionIndex() + 1;
        if (next >= session.getQuestions().size()) {
            session.setStatus(GameEnums.SessionStatus.FINISHED);
            dashboardPersistenceService.upsertFromSession(session);
            publish(session.getId(), ApiDtos.SessionEvent.builder()
                    .type("GAME_FINISHED")
                    .sessionId(session.getId())
                    .status(session.getStatus())
                    .leaderboard(toLeaderboard(session))
                    .serverTime(Instant.now())
                    .build());
            return;
        }
        if (session.getCurrentQuestionIndex() >= 0) {
            QuizQuestion prevQ = session.getQuestions().get(session.getCurrentQuestionIndex());
            applyScoringForQuestion(session, prevQ); // idempotent via scoredQuestionIds
        }
        session.setCurrentQuestionIndex(next);
        session.setStatus(GameEnums.SessionStatus.RUNNING);
        session.setCurrentQuestionStartedAt(Instant.now());
        session.setLastActivityAt(Instant.now());

        QuizQuestion q = session.getQuestions().get(next);
        session.getAnswersByQuestion().put(q.getId(), new ConcurrentHashMap<>());
        dashboardPersistenceService.upsertFromSession(session);
        publish(session.getId(), ApiDtos.SessionEvent.builder()
                .type("QUESTION_STARTED")
                .sessionId(session.getId())
                .status(session.getStatus())
                .question(ApiDtos.QuestionView.builder()
                        .id(q.getId())
                        .question(q.getContent())
                        .choices(q.getChoices())
                        .timerSeconds(q.getTimerSeconds())
                        .answerMode(q.getAnswerMode())
                        .source(q.getSource())
                        .index(next + 1)
                        .total(session.getQuestions().size())
                        .build())
                .leaderboard(toLeaderboard(session))
                .serverTime(Instant.now())
                .build());
    }

    public void submitAnswer(ApiDtos.SubmitAnswerCommand command) {
        SessionState session = get(command.getSessionId());
        if (session.getCurrentQuestionIndex() < 0 || session.getCurrentQuestionIndex() >= session.getQuestions().size()) {
            return;
        }
        QuizQuestion current = session.getQuestions().get(session.getCurrentQuestionIndex());
        if (!current.getId().equals(command.getQuestionId())) {
            return;
        }
        // Players can edit their answer until narrator reveals the question.
        if (session.getRevealedQuestionIds().contains(current.getId())) {
            return;
        }
        Map<String, PlayerAnswer> answers = session.getAnswersByQuestion().computeIfAbsent(current.getId(), k -> new ConcurrentHashMap<>());
        answers.put(command.getPlayerId(), PlayerAnswer.builder()
                .playerId(command.getPlayerId())
                .questionId(command.getQuestionId())
                .selectedChoice(command.getSelectedChoice())
                .responseTimeMs(command.getResponseTimeMs())
                .submittedAt(Instant.now())
                .build());
        session.setLastActivityAt(Instant.now());
        dashboardPersistenceService.upsertFromSession(session);
    }

    public void revealCurrentQuestion(String sessionId, String hostId) {
        SessionState session = get(sessionId);
        if (!session.getHostId().equals(hostId) || session.getCurrentQuestionIndex() < 0) {
            return;
        }
        QuizQuestion q = session.getQuestions().get(session.getCurrentQuestionIndex());
        if (!isTimerFinished(session, q)) {
            return;
        }
        session.getRevealedQuestionIds().add(q.getId());
        session.setLastActivityAt(Instant.now());
        List<ApiDtos.AnswerResultView> results = applyScoringForQuestion(session, q);
        dashboardPersistenceService.upsertFromSession(session);
        publish(session.getId(), ApiDtos.SessionEvent.builder()
                .type("QUESTION_REVEAL")
                .sessionId(session.getId())
                .status(session.getStatus())
                .question(ApiDtos.QuestionView.builder()
                        .id(q.getId())
                        .question(q.getContent())
                        .choices(q.getChoices())
                        .timerSeconds(q.getTimerSeconds())
                        .answerMode(q.getAnswerMode())
                        .source(q.getSource())
                        .index(session.getCurrentQuestionIndex() + 1)
                        .total(session.getQuestions().size())
                        .build())
                .correctAnswer(q.getCorrectAnswer())
                .answerResults(results)
                .leaderboard(toLeaderboard(session))
                .serverTime(Instant.now())
                .build());
    }

    public void removePlayer(String sessionId, String hostId, String playerId) {
        SessionState session = get(sessionId);
        if (!session.getHostId().equals(hostId)) {
            throw new IllegalArgumentException("Only host can remove players");
        }
        if (playerId == null || playerId.isBlank() || playerId.equals(session.getHostId())) {
            return;
        }
        PlayerState removed = session.getPlayers().remove(playerId);
        session.getPlayerJoinedAt().remove(playerId);
        if (removed == null) {
            return;
        }
        for (Map<String, PlayerAnswer> answers : session.getAnswersByQuestion().values()) {
            answers.remove(playerId);
        }
        session.setLastActivityAt(Instant.now());
        dashboardPersistenceService.upsertFromSession(session);
        broadcastLobby(session, removed.getName() + " a ete retire de la session");
    }

    private List<ApiDtos.AnswerResultView> applyScoringForQuestion(SessionState session, QuizQuestion q) {
        if (session.getScoredQuestionIds().contains(q.getId())) {
            return buildAnswerResultsWithoutScoring(session, q);
        }
        Map<String, PlayerAnswer> answers = session.getAnswersByQuestion().getOrDefault(q.getId(), Map.of());
        String firstCorrectPlayerId = null;
        long firstCorrectMs = Long.MAX_VALUE;
        for (PlayerAnswer answer : answers.values()) {
            if (answer.getSelectedChoice() == q.getCorrectAnswer() && answer.getResponseTimeMs() < firstCorrectMs) {
                firstCorrectMs = answer.getResponseTimeMs();
                firstCorrectPlayerId = answer.getPlayerId();
            }
        }
        List<ApiDtos.AnswerResultView> results = new ArrayList<>();
        for (PlayerState p : session.getPlayers().values()) {
            PlayerAnswer a = answers.get(p.getId());
            if (a == null || a.getSelectedChoice() != q.getCorrectAnswer()) {
                p.setComboCount(0);
                results.add(ApiDtos.AnswerResultView.builder()
                        .playerId(p.getId())
                        .playerName(p.getName())
                        .selectedChoice(a == null ? null : a.getSelectedChoice())
                        .correct(false)
                        .pointsAwarded(0)
                        .build());
                continue;
            }
            int gained;
            if (session.getScoringMode() == GameEnums.ScoringMode.FIXED) {
                gained = 10;
                p.setComboCount(0);
            } else {
                int base = (int) Math.max(0, 1000 - (a.getResponseTimeMs() / 1000.0 * 50));
                int bonus = 0;
                if (q.getAnswerMode() == GameEnums.AnswerMode.SPEED && p.getId().equals(firstCorrectPlayerId)) {
                    bonus += 200;
                }
                p.setComboCount(p.getComboCount() + 1);
                if (p.getComboCount() >= 3) {
                    bonus += 300;
                }
                gained = base + bonus;
            }
            p.setScore(p.getScore() + gained);
            results.add(ApiDtos.AnswerResultView.builder()
                    .playerId(p.getId())
                    .playerName(p.getName())
                    .selectedChoice(a.getSelectedChoice())
                    .correct(true)
                    .pointsAwarded(gained)
                    .build());
        }
        session.getScoredQuestionIds().add(q.getId());
        return results;
    }

    private List<ApiDtos.AnswerResultView> buildAnswerResultsWithoutScoring(SessionState session, QuizQuestion q) {
        Map<String, PlayerAnswer> answers = session.getAnswersByQuestion().getOrDefault(q.getId(), Map.of());
        List<ApiDtos.AnswerResultView> out = new ArrayList<>();
        for (PlayerState p : session.getPlayers().values()) {
            PlayerAnswer a = answers.get(p.getId());
            boolean correct = a != null && a.getSelectedChoice() == q.getCorrectAnswer();
            out.add(ApiDtos.AnswerResultView.builder()
                    .playerId(p.getId())
                    .playerName(p.getName())
                    .selectedChoice(a == null ? null : a.getSelectedChoice())
                    .correct(correct)
                    .pointsAwarded(0)
                    .build());
        }
        return out;
    }

    private void broadcastLobby(SessionState session, String message) {
        publish(session.getId(), ApiDtos.SessionEvent.builder()
                .type("LOBBY_UPDATED")
                .sessionId(session.getId())
                .status(session.getStatus())
                .leaderboard(toLeaderboard(session))
                .message(message)
                .serverTime(Instant.now())
                .build());
    }

    private List<ApiDtos.PlayerView> toLeaderboard(SessionState session) {
        return session.getPlayers().values().stream()
                .sorted(Comparator.comparingInt(PlayerState::getScore).reversed())
                .map(p -> ApiDtos.PlayerView.builder().id(p.getId()).name(p.getName()).score(p.getScore()).build())
                .toList();
    }

    private void publish(String sessionId, ApiDtos.SessionEvent event) {
        messagingTemplate.convertAndSend("/topic/session/" + sessionId, event);
    }

    private boolean isTimerFinished(SessionState session, QuizQuestion q) {
        Instant start = session.getCurrentQuestionStartedAt();
        if (start == null) {
            return false;
        }
        Instant end = start.plusSeconds(Math.max(1, q.getTimerSeconds()));
        return !Instant.now().isBefore(end);
    }

    private SessionState get(String sessionId) {
        return sessionStore.findById(sessionId).orElseThrow(() -> new IllegalArgumentException("Session not found"));
    }

    /**
     * Future monetization hook.
     * PRO MAX => 100 cents, PRO MAX+ => 200 cents, others => free.
     */
    private int priceForLevel(GameEnums.LevelOption level) {
        return switch (level) {
            case MUSLIM_PRO_MAX -> 100;
            case MUSLIM_PRO_MAX_PLUS -> 200;
            default -> 0;
        };
    }

    private String resolveBillingAccountId(ApiDtos.CreateSessionRequest request) {
        if (request.getAccountId() != null && !request.getAccountId().isBlank()) {
            return request.getAccountId().trim();
        }
        return request.getHostName();
    }
}
