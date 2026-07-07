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

import java.time.Duration;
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
    private final ConcurrentHashMap<String, Object> materializeLocks = new ConcurrentHashMap<>();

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
        String billingAccountId = resolveBillingAccountId(request);
        billingService.assertSessionAllowed(billingAccountId, false);
        int timer = 10;
        GameEnums.ScoringMode scoringMode = GameEnums.ScoringMode.FIXED;
        SessionState session = SessionState.create(
                hostId,
                billingAccountId,
                request.getLanguage(),
                request.getLevel(),
                timer,
                scoringMode,
                true,
                10);
        session.getPlayers().put(hostId, PlayerState.builder().id(hostId).name(request.getHostName()).score(0).comboCount(0).build());
        session.getPlayerJoinedAt().put(hostId, Instant.now());
        session.setLastActivityAt(Instant.now());
        sessionStore.save(session);
        billingService.registerSessionCreated(billingAccountId);
        // Pas d’upsert dashboard ici : écriture JSON disque lente ; la session est en mémoire et sera
        // persistée au prochain GET /dashboard ou à la prochaine mise à jour de partie.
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

    public ApiDtos.SessionLobbySnapshot getLobbySnapshot(String sessionId) {
        SessionState session = get(sessionId);
        return ApiDtos.SessionLobbySnapshot.builder()
                .sessionId(session.getId())
                .status(session.getStatus())
                .lockChoiceAfterTimerEnds(session.isLockChoiceAfterTimerEnds())
                .useSpeedScoring(useSpeedScoringFlag(session))
                .timerSeconds(session.getQuestionTimerSeconds())
                .questionCount(lobbyQuestionCount(session))
                .language(session.getLanguage())
                .leaderboard(toLeaderboard(session))
                .serverTime(Instant.now())
                .currentQuestion(currentQuestionView(session))
                .build();
    }

    private ApiDtos.QuestionView currentQuestionView(SessionState session) {
        int index = session.getCurrentQuestionIndex();
        if (index < 0 || session.getQuestions() == null || index >= session.getQuestions().size()) {
            return null;
        }
        QuizQuestion q = session.getQuestions().get(index);
        return ApiDtos.QuestionView.builder()
                .id(q.getId())
                .bankQuestionId(q.getBankQuestionId())
                .question(q.getContent())
                .choices(q.getChoices())
                .timerSeconds(q.getTimerSeconds())
                .answerMode(q.getAnswerMode())
                .source(q.getSource())
                .index(index + 1)
                .total(session.getQuestions().size())
                .build();
    }

    public void updateSessionPreferences(String sessionId, ApiDtos.UpdateSessionPreferencesRequest request) {
        SessionState session = get(sessionId);
        if (!session.getHostId().equals(request.getHostId())) {
            throw new IllegalArgumentException("Seul le narrateur peut modifier ces paramètres.");
        }
        if (session.getStatus() != GameEnums.SessionStatus.WAITING) {
            throw new IllegalArgumentException("La partie a déjà commencé : ces paramètres ne sont plus modifiables.");
        }
        if (request.getLockChoiceAfterTimerEnds() == null
                && request.getUseSpeedScoring() == null
                && request.getTimerSeconds() == null
                && request.getQuestionCount() == null
                && request.getLanguage() == null) {
            throw new IllegalArgumentException("Indique au moins un paramètre à mettre à jour.");
        }
        if (request.getLockChoiceAfterTimerEnds() != null) {
            session.setLockChoiceAfterTimerEnds(Boolean.TRUE.equals(request.getLockChoiceAfterTimerEnds()));
        }
        if (request.getUseSpeedScoring() != null) {
            session.setScoringMode(Boolean.TRUE.equals(request.getUseSpeedScoring())
                    ? GameEnums.ScoringMode.TIME_BASED
                    : GameEnums.ScoringMode.FIXED);
        }
        if (request.getTimerSeconds() != null) {
            int t = snapQuestionTimerSeconds(request.getTimerSeconds());
            session.setQuestionTimerSeconds(t);
            for (QuizQuestion q : session.getQuestions()) {
                q.setTimerSeconds(t);
            }
        }
        if (request.getQuestionCount() != null) {
            session.setPlannedQuestionCount(normalizeLobbyQuestionCount(request.getQuestionCount()));
        }
        if (request.getLanguage() != null) {
            session.setLanguage(request.getLanguage());
        }
        session.setLastActivityAt(Instant.now());
        sessionStore.save(session);
        dashboardPersistenceService.upsertFromSession(session);
        broadcastLobby(session, "Paramètres de session mis à jour");
    }

    public ApiDtos.SessionJoinResponse joinSession(String sessionId, ApiDtos.JoinSessionRequest request) {
        SessionState session = get(sessionId);
        String playerId = UUID.randomUUID().toString();
        session.getPlayers().put(playerId, PlayerState.builder().id(playerId).name(request.getFirstName()).score(0).comboCount(0).build());
        session.getPlayerJoinedAt().put(playerId, Instant.now());
        session.setLastActivityAt(Instant.now());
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
        if (session.getQuestions().isEmpty()) {
            if (session.getCurrentQuestionIndex() != -1) {
                throw new IllegalStateException("État de session invalide.");
            }
            if (session.getStatus() != GameEnums.SessionStatus.WAITING) {
                throw new IllegalArgumentException("Impossible de démarrer : la session n'est plus en attente.");
            }
            Object lock = materializeLocks.computeIfAbsent(session.getId(), k -> new Object());
            synchronized (lock) {
                SessionState fresh = get(command.getSessionId());
                if (fresh.getQuestions().isEmpty()) {
                    fresh.setQuestionGenerationStartedAt(Instant.now());
                    sessionStore.save(fresh);
                    materializeQuestionsForSession(fresh);
                }
            }
            session = get(command.getSessionId());
            if (session.getQuestions().isEmpty()) {
                throw new IllegalStateException("Aucune question n'a pu être générée pour cette session.");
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
        session.setStatus(GameEnums.SessionStatus.STARTED);
        session.setCurrentQuestionStartedAt(Instant.now());
        session.setLastActivityAt(Instant.now());
        if (next == 0 && session.getGenerationToFirstQuestionMs() == null && session.getQuestionGenerationStartedAt() != null) {
            long elapsedMs = Duration.between(session.getQuestionGenerationStartedAt(), Instant.now()).toMillis();
            session.setGenerationToFirstQuestionMs((int) Math.min(Integer.MAX_VALUE, Math.max(0, elapsedMs)));
        }

        QuizQuestion q = session.getQuestions().get(next);
        session.getAnswersByQuestion().put(q.getId(), new ConcurrentHashMap<>());
        dashboardPersistenceService.upsertFromSession(session);
        publish(session.getId(), ApiDtos.SessionEvent.builder()
                .type("QUESTION_STARTED")
                .sessionId(session.getId())
                .status(session.getStatus())
                .lockChoiceAfterTimerEnds(session.isLockChoiceAfterTimerEnds())
                .useSpeedScoring(useSpeedScoringFlag(session))
                .question(ApiDtos.QuestionView.builder()
                        .id(q.getId())
                        .bankQuestionId(q.getBankQuestionId())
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
        // Players can edit their answer until narrator reveals the question,
        // unless the session locks answers when the timer ends.
        if (session.getRevealedQuestionIds().contains(current.getId())) {
            return;
        }
        if (isAnswerWindowClosedByTimer(session, current)) {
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
                .lockChoiceAfterTimerEnds(session.isLockChoiceAfterTimerEnds())
                .useSpeedScoring(useSpeedScoringFlag(session))
                .question(ApiDtos.QuestionView.builder()
                        .id(q.getId())
                        .bankQuestionId(q.getBankQuestionId())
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
                .lockChoiceAfterTimerEnds(session.isLockChoiceAfterTimerEnds())
                .useSpeedScoring(useSpeedScoringFlag(session))
                .timerSeconds(session.getQuestionTimerSeconds())
                .questionCount(lobbyQuestionCount(session))
                .language(session.getLanguage())
                .leaderboard(toLeaderboard(session))
                .message(message)
                .serverTime(Instant.now())
                .build());
    }

    private static boolean useSpeedScoringFlag(SessionState session) {
        return session.getScoringMode() == GameEnums.ScoringMode.TIME_BASED;
    }

    /** Lobby : seulement 5, 10, 15 ou 20 s (aligné sur le front). */
    private static int snapQuestionTimerSeconds(int sec) {
        int[] opts = {5, 10, 15, 20};
        int clamped = Math.min(20, Math.max(5, sec));
        int best = opts[0];
        int bestDiff = Math.abs(clamped - best);
        for (int o : opts) {
            int d = Math.abs(clamped - o);
            if (d < bestDiff) {
                best = o;
                bestDiff = d;
            }
        }
        return best;
    }

    private static int normalizeLobbyQuestionCount(int n) {
        if (n == 10 || n == 20) {
            return n;
        }
        throw new IllegalArgumentException("Choisis 10 ou 20 questions pour l'instant.");
    }

    private static int lobbyQuestionCount(SessionState session) {
        if (session.getQuestions() == null || session.getQuestions().isEmpty()) {
            return Math.max(1, session.getPlannedQuestionCount());
        }
        return session.getQuestions().size();
    }

    private void materializeQuestionsForSession(SessionState session) {
        String billingId = session.getBillingAccountId();
        if (billingId == null || billingId.isBlank()) {
            throw new IllegalArgumentException("Compte de facturation manquant pour générer les questions.");
        }
        boolean useOpenAi = false;
        billingService.assertSessionAllowed(billingId, useOpenAi);
        int n = Math.max(1, session.getPlannedQuestionCount());
        AiQuestionService.GenerationReport report = aiQuestionService.generateQuestionsReport(
                session.getLanguage(), session.getLevel(), n);
        int timer = session.getQuestionTimerSeconds();
        List<QuizQuestion> questions = new ArrayList<>(report.questions());
        for (QuizQuestion q : questions) {
            q.setTimerSeconds(timer);
        }
        session.setQuestions(questions);
        session.getAnswersByQuestion().clear();
        session.getScoredQuestionIds().clear();
        session.getRevealedQuestionIds().clear();
        session.setGenerationModeUsed(report.effectiveSource());
        session.setOpenAiCallCount(report.openAiCalls());
        session.setEstimatedPromptTokens(report.estimatedPromptTokens());
        session.setEstimatedCompletionTokens(report.estimatedCompletionTokens());
        session.setEstimatedTotalTokens(report.estimatedTotalTokens());
        session.setLastActivityAt(Instant.now());
        sessionStore.save(session);
        dashboardPersistenceService.upsertFromSession(session);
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

    private boolean isAnswerWindowClosedByTimer(SessionState session, QuizQuestion q) {
        if (!session.isLockChoiceAfterTimerEnds()) {
            return false;
        }
        return isTimerFinished(session, q);
    }

    private SessionState get(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("Session not found");
        }
        String id = sessionId.trim().toUpperCase();
        return sessionStore.findById(id).orElseThrow(() -> new IllegalArgumentException("Session not found"));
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
