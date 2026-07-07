package com.sabaa.quiz.service;

import com.sabaa.quiz.dto.ApiDtos;
import com.sabaa.quiz.model.GameEnums;
import com.sabaa.quiz.model.SessionModels.PlayerAnswer;
import com.sabaa.quiz.model.SessionModels.PlayerState;
import com.sabaa.quiz.model.SessionModels.QuizQuestion;
import com.sabaa.quiz.model.SessionModels.SessionState;
import com.sabaa.quiz.quran.QuranSettingsService;
import com.sabaa.quiz.store.InMemorySessionStore;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class DashboardService {
    // Approximate prices for gpt-4o-mini (USD per 1M tokens).
    private static final double INPUT_PRICE_PER_MILLION = 0.15;
    private static final double OUTPUT_PRICE_PER_MILLION = 0.60;

    private final InMemorySessionStore store;
    private final AiQuestionService aiQuestionService;
    private final DashboardPersistenceService dashboardPersistenceService;
    private final BillingService billingService;
    private final ClaimService claimService;
    private final QuestionReportService questionReportService;
    private final QuranSettingsService quranSettingsService;
    private final GeneratedQuestionBankService generatedQuestionBankService;

    public DashboardService(
            InMemorySessionStore store,
            AiQuestionService aiQuestionService,
            DashboardPersistenceService dashboardPersistenceService,
            BillingService billingService,
            ClaimService claimService,
            QuestionReportService questionReportService,
            QuranSettingsService quranSettingsService,
            GeneratedQuestionBankService generatedQuestionBankService
    ) {
        this.store = store;
        this.aiQuestionService = aiQuestionService;
        this.dashboardPersistenceService = dashboardPersistenceService;
        this.billingService = billingService;
        this.claimService = claimService;
        this.questionReportService = questionReportService;
        this.quranSettingsService = quranSettingsService;
        this.generatedQuestionBankService = generatedQuestionBankService;
    }

    public ApiDtos.DashboardResponse loadQuestionBank(Integer questionsPerLanguage) {
        int perLanguage = questionsPerLanguage == null ? 50 : questionsPerLanguage;
        aiQuestionService.loadQuestionBank(perLanguage);
        return dashboard();
    }

    public ApiDtos.DashboardResponse dashboard() {
        Map<String, DashboardPersistenceService.PersistedSession> combined = new HashMap<>(dashboardPersistenceService.findAll());
        Map<String, SessionState> liveSessions = store.findAll();
        for (SessionState live : liveSessions.values()) {
            dashboardPersistenceService.upsertFromSession(live);
            combined.put(live.getId(), dashboardPersistenceService.findAll().get(live.getId()));
        }
        List<DashboardPersistenceService.PersistedSession> sessions = new ArrayList<>(combined.values());

        int totalSessions = sessions.size();
        int openSessions = (int) sessions.stream().filter(s -> !"FINISHED".equalsIgnoreCase(s.status())).count();
        int finishedSessions = totalSessions - openSessions;
        Set<String> distinctPlayers = new HashSet<>();

        int totalAnswers = 0;
        int totalCorrect = 0;
        int totalWrong = 0;

        Map<DayOfWeek, Integer> sessionsByDay = initDayMap();
        Map<DayOfWeek, Integer> joinsByDay = initDayMap();
        List<ApiDtos.SessionDashboardView> sessionViews = new ArrayList<>();

        for (DashboardPersistenceService.PersistedSession s : sessions) {
            if (s.openedAt() != null) {
                DayOfWeek dow = s.openedAt().atZone(ZoneId.systemDefault()).getDayOfWeek();
                sessionsByDay.compute(dow, (k, v) -> v + 1);
            }

            distinctPlayers.addAll(s.players().stream().map(DashboardPersistenceService.PersistedPlayerStats::playerId).toList());
            for (var joined : s.playerJoinedAt()) {
                if (joined != null) {
                    DayOfWeek dow = joined.atZone(ZoneId.systemDefault()).getDayOfWeek();
                    joinsByDay.compute(dow, (k, v) -> v + 1);
                }
            }

            totalAnswers += s.totalAnswers();
            totalCorrect += s.totalCorrect();
            totalWrong += s.totalWrong();

            List<ApiDtos.PlayerAnswerStatsView> players = s.players().stream()
                    .map(p -> ApiDtos.PlayerAnswerStatsView.builder()
                            .playerId(p.playerId())
                            .playerName(p.playerName())
                            .correctAnswers(p.correctAnswers())
                            .wrongAnswers(p.wrongAnswers())
                            .build())
                    .sorted((a, b) -> Integer.compare((b.getCorrectAnswers() - b.getWrongAnswers()),
                            (a.getCorrectAnswers() - a.getWrongAnswers())))
                    .toList();

            sessionViews.add(ApiDtos.SessionDashboardView.builder()
                    .sessionId(s.sessionId())
                    .status(normalizeDashboardStatus(s.status()))
                    .language(s.language())
                    .level(s.level())
                    .openedAt(s.openedAt())
                    .generationModeUsed(s.generationModeUsed())
                    .openAiCallCount(s.openAiCallCount())
                    .estimatedPromptTokens(s.estimatedPromptTokens())
                    .estimatedCompletionTokens(s.estimatedCompletionTokens())
                    .estimatedTotalTokens(s.estimatedTotalTokens())
                    .estimatedQuotaUsd(estimateQuotaUsd(s.estimatedPromptTokens(), s.estimatedCompletionTokens()))
                    .totalPlayers(s.totalPlayers())
                    .totalAnswers(s.totalAnswers())
                    .totalCorrect(s.totalCorrect())
                    .totalWrong(s.totalWrong())
                    .generationToFirstQuestionSeconds(toGenerationSeconds(s.generationToFirstQuestionMs()))
                    .players(players)
                    .build());
        }

        sessionViews.sort((a, b) -> {
            if (a.getOpenedAt() == null && b.getOpenedAt() == null) return 0;
            if (a.getOpenedAt() == null) return 1;
            if (b.getOpenedAt() == null) return -1;
            return b.getOpenedAt().compareTo(a.getOpenedAt());
        });

        double avgPlayers = totalSessions == 0 ? 0.0 : sessions.stream().mapToInt(DashboardPersistenceService.PersistedSession::totalPlayers).average().orElse(0.0);
        List<ApiDtos.ClaimView> claims = claimService.findAll().stream()
                .map(c -> ApiDtos.ClaimView.builder()
                        .id(c.id())
                        .sessionId(c.sessionId())
                        .playerId(c.playerId())
                        .playerName(c.playerName())
                        .questionId(c.questionId())
                        .questionText(c.questionText())
                        .userSelectedAnswer(c.userSelectedAnswer())
                        .siteCorrectAnswer(c.siteCorrectAnswer())
                        .otherChoices(c.otherChoices())
                        .message(c.message())
                        .read(c.read())
                        .createdAt(c.createdAt())
                        .build())
                .toList();

        List<ApiDtos.QuestionReportDashboardView> questionReports = questionReportService.listReportsForDashboard();
        long unreadQuestionReports = questionReportService.countUnreadReports();

        return ApiDtos.DashboardResponse.builder()
                .totalSessions(totalSessions)
                .openSessions(openSessions)
                .finishedSessions(finishedSessions)
                .totalDistinctPlayers(distinctPlayers.size())
                .openAiConfigured(aiQuestionService.isOpenAiConfigured())
                .questionSource("BANK_LOCAL")
                .avgPlayersPerSession(Math.round(avgPlayers * 100.0) / 100.0)
                .totalAnswers(totalAnswers)
                .totalCorrectAnswers(totalCorrect)
                .totalWrongAnswers(totalWrong)
                .sessionsByWeekday(dayViews(sessionsByDay))
                .joinsByWeekday(dayViews(joinsByDay))
                .sessions(sessionViews)
                .generationMode(aiQuestionService.getGenerationMode().name())
                .billingMode(billingPersistenceMode())
                .paymentFlowEnabled(billingService.isPaymentFlowEnabled())
                .unreadClaims(claimService.unreadCount())
                .claims(claims)
                .unreadQuestionReports(unreadQuestionReports)
                .questionReports(questionReports)
                .quranSettings(quranSettingsService.currentSettings())
                .generatedQuestionBankCount(generatedQuestionBankService.countAll())
                .lastBankLoad(toBankLoadView(aiQuestionService.getLastBankLoadReport()))
                .build();
    }

    private static ApiDtos.BankLoadResultView toBankLoadView(AiQuestionService.BankLoadReport report) {
        if (report == null) {
            return null;
        }
        return ApiDtos.BankLoadResultView.builder()
                .questionsPerLanguage(report.questionsPerLanguage())
                .questionsRequestedTotal(report.questionsRequestedTotal())
                .questionsAccepted(report.questionsAccepted())
                .openAiCalls(report.openAiCalls())
                .estimatedTotalTokens(report.estimatedTotalTokens())
                .estimatedQuotaUsd(estimateQuotaUsd(
                        (int) Math.ceil(report.promptChars() / 4.0),
                        (int) Math.ceil(report.completionChars() / 4.0)))
                .durationMs(report.durationMs())
                .batchErrors(report.batchErrors())
                .build();
    }

    private String billingPersistenceMode() {
        return billingService.getMonetizationMode().name();
    }

    private static Map<DayOfWeek, Integer> initDayMap() {
        Map<DayOfWeek, Integer> m = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek d : DayOfWeek.values()) {
            m.put(d, 0);
        }
        return m;
    }

    private static List<ApiDtos.DayCountView> dayViews(Map<DayOfWeek, Integer> source) {
        List<DayOfWeek> order = List.of(
                DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY
        );
        return order.stream()
                .map(d -> ApiDtos.DayCountView.builder()
                        .day(d.name())
                        .count(source.getOrDefault(d, 0))
                        .build())
                .toList();
    }

    private static double estimateQuotaUsd(int promptTokens, int completionTokens) {
        double inCost = (Math.max(0, promptTokens) / 1_000_000.0) * INPUT_PRICE_PER_MILLION;
        double outCost = (Math.max(0, completionTokens) / 1_000_000.0) * OUTPUT_PRICE_PER_MILLION;
        return Math.round((inCost + outCost) * 1_000_000.0) / 1_000_000.0;
    }

    private static Double toGenerationSeconds(Integer generationToFirstQuestionMs) {
        if (generationToFirstQuestionMs == null || generationToFirstQuestionMs < 0) {
            return null;
        }
        return Math.round(generationToFirstQuestionMs / 10.0) / 100.0;
    }

    /** Ancien libellé RUNNING → STARTED (session démarrée, questions générées). */
    private static String normalizeDashboardStatus(String status) {
        if (status == null || status.isBlank()) {
            return "WAITING";
        }
        if ("RUNNING".equalsIgnoreCase(status)) {
            return "STARTED";
        }
        return status.trim().toUpperCase();
    }
}
