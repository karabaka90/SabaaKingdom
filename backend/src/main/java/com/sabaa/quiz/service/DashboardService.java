package com.sabaa.quiz.service;

import com.sabaa.quiz.dto.ApiDtos;
import com.sabaa.quiz.model.GameEnums;
import com.sabaa.quiz.model.SessionModels.PlayerAnswer;
import com.sabaa.quiz.model.SessionModels.PlayerState;
import com.sabaa.quiz.model.SessionModels.QuizQuestion;
import com.sabaa.quiz.model.SessionModels.SessionState;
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

    public DashboardService(InMemorySessionStore store, AiQuestionService aiQuestionService) {
        this.store = store;
        this.aiQuestionService = aiQuestionService;
    }

    public ApiDtos.DashboardResponse dashboard() {
        Map<String, SessionState> all = store.findAll();
        List<SessionState> sessions = new ArrayList<>(all.values());

        int totalSessions = sessions.size();
        int openSessions = (int) sessions.stream().filter(s -> s.getStatus() != GameEnums.SessionStatus.FINISHED).count();
        int finishedSessions = totalSessions - openSessions;
        Set<String> distinctPlayers = new HashSet<>();

        int totalAnswers = 0;
        int totalCorrect = 0;
        int totalWrong = 0;

        Map<DayOfWeek, Integer> sessionsByDay = initDayMap();
        Map<DayOfWeek, Integer> joinsByDay = initDayMap();
        List<ApiDtos.SessionDashboardView> sessionViews = new ArrayList<>();

        for (SessionState s : sessions) {
            if (s.getOpenedAt() != null) {
                DayOfWeek dow = s.getOpenedAt().atZone(ZoneId.systemDefault()).getDayOfWeek();
                sessionsByDay.compute(dow, (k, v) -> v + 1);
            }

            distinctPlayers.addAll(s.getPlayers().keySet());
            for (var joined : s.getPlayerJoinedAt().values()) {
                if (joined != null) {
                    DayOfWeek dow = joined.atZone(ZoneId.systemDefault()).getDayOfWeek();
                    joinsByDay.compute(dow, (k, v) -> v + 1);
                }
            }

            int sessionTotalAnswers = 0;
            int sessionCorrect = 0;
            int sessionWrong = 0;
            Map<String, int[]> perPlayer = new HashMap<>(); // [correct, wrong]

            for (QuizQuestion q : s.getQuestions()) {
                Map<String, PlayerAnswer> answers = s.getAnswersByQuestion().getOrDefault(q.getId(), Map.of());
                for (PlayerAnswer a : answers.values()) {
                    sessionTotalAnswers++;
                    boolean correct = a.getSelectedChoice() == q.getCorrectAnswer();
                    if (correct) {
                        sessionCorrect++;
                    } else {
                        sessionWrong++;
                    }
                    int[] stat = perPlayer.computeIfAbsent(a.getPlayerId(), k -> new int[]{0, 0});
                    if (correct) {
                        stat[0]++;
                    } else {
                        stat[1]++;
                    }
                }
            }

            totalAnswers += sessionTotalAnswers;
            totalCorrect += sessionCorrect;
            totalWrong += sessionWrong;

            List<ApiDtos.PlayerAnswerStatsView> players = s.getPlayers().values().stream()
                    .map(p -> toPlayerStats(p, perPlayer.getOrDefault(p.getId(), new int[]{0, 0})))
                    .sorted((a, b) -> Integer.compare((b.getCorrectAnswers() - b.getWrongAnswers()),
                            (a.getCorrectAnswers() - a.getWrongAnswers())))
                    .toList();

            sessionViews.add(ApiDtos.SessionDashboardView.builder()
                    .sessionId(s.getId())
                    .status(s.getStatus().name())
                    .language(s.getLanguage().name())
                    .level(s.getLevel().name())
                    .openedAt(s.getOpenedAt())
                    .generationModeUsed(s.getGenerationModeUsed())
                    .openAiCallCount(s.getOpenAiCallCount())
                    .estimatedPromptTokens(s.getEstimatedPromptTokens())
                    .estimatedCompletionTokens(s.getEstimatedCompletionTokens())
                    .estimatedTotalTokens(s.getEstimatedTotalTokens())
                    .estimatedQuotaUsd(estimateQuotaUsd(s.getEstimatedPromptTokens(), s.getEstimatedCompletionTokens()))
                    .totalPlayers(s.getPlayers().size())
                    .totalAnswers(sessionTotalAnswers)
                    .totalCorrect(sessionCorrect)
                    .totalWrong(sessionWrong)
                    .players(players)
                    .build());
        }

        sessionViews.sort((a, b) -> {
            if (a.getOpenedAt() == null && b.getOpenedAt() == null) return 0;
            if (a.getOpenedAt() == null) return 1;
            if (b.getOpenedAt() == null) return -1;
            return b.getOpenedAt().compareTo(a.getOpenedAt());
        });

        double avgPlayers = totalSessions == 0 ? 0.0 : sessions.stream().mapToInt(s -> s.getPlayers().size()).average().orElse(0.0);

        return ApiDtos.DashboardResponse.builder()
                .totalSessions(totalSessions)
                .openSessions(openSessions)
                .finishedSessions(finishedSessions)
                .totalDistinctPlayers(distinctPlayers.size())
                .openAiConfigured(aiQuestionService.isOpenAiConfigured())
                .questionSource(aiQuestionService.getGenerationMode() == AiQuestionService.GenerationMode.FALLBACK_ONLY
                        ? "FALLBACK_LOCAL"
                        : (aiQuestionService.isOpenAiConfigured() ? "OPENAI" : "FALLBACK_LOCAL"))
                .avgPlayersPerSession(Math.round(avgPlayers * 100.0) / 100.0)
                .totalAnswers(totalAnswers)
                .totalCorrectAnswers(totalCorrect)
                .totalWrongAnswers(totalWrong)
                .sessionsByWeekday(dayViews(sessionsByDay))
                .joinsByWeekday(dayViews(joinsByDay))
                .sessions(sessionViews)
                .generationMode(aiQuestionService.getGenerationMode().name())
                .build();
    }

    private static ApiDtos.PlayerAnswerStatsView toPlayerStats(PlayerState p, int[] stat) {
        return ApiDtos.PlayerAnswerStatsView.builder()
                .playerId(p.getId())
                .playerName(p.getName())
                .correctAnswers(stat[0])
                .wrongAnswers(stat[1])
                .build();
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
}
