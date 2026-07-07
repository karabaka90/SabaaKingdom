package com.sabaa.quiz.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sabaa.quiz.model.SessionModels.PlayerAnswer;
import com.sabaa.quiz.model.SessionModels.PlayerState;
import com.sabaa.quiz.model.SessionModels.QuizQuestion;
import com.sabaa.quiz.model.SessionModels.SessionState;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class DashboardPersistenceService {

    public record PersistedPlayerStats(String playerId, String playerName, int correctAnswers, int wrongAnswers) {}

    public record PersistedSession(
            String sessionId,
            String status,
            String language,
            String level,
            Instant openedAt,
            int totalPlayers,
            int totalAnswers,
            int totalCorrect,
            int totalWrong,
            String generationModeUsed,
            int openAiCallCount,
            int estimatedPromptTokens,
            int estimatedCompletionTokens,
            int estimatedTotalTokens,
            Integer generationToFirstQuestionMs,
            List<Instant> playerJoinedAt,
            List<PersistedPlayerStats> players
    ) {}

    private final ObjectMapper objectMapper;
    private final Path dataPath;
    private final Map<String, PersistedSession> sessions = new ConcurrentHashMap<>();

    public DashboardPersistenceService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.dataPath = Paths.get(System.getProperty("user.home"), ".sabaa-dashboard-sessions.json");
        load();
    }

    public Map<String, PersistedSession> findAll() {
        return Map.copyOf(sessions);
    }

    public synchronized void upsertFromSession(SessionState s) {
        if (s == null || s.getId() == null || s.getId().isBlank()) {
            return;
        }
        Map<String, int[]> perPlayer = new ConcurrentHashMap<>();
        int totalAnswers = 0;
        int totalCorrect = 0;
        int totalWrong = 0;

        for (QuizQuestion q : s.getQuestions()) {
            Map<String, PlayerAnswer> answers = s.getAnswersByQuestion().getOrDefault(q.getId(), Map.of());
            for (PlayerAnswer a : answers.values()) {
                totalAnswers++;
                boolean correct = a.getSelectedChoice() == q.getCorrectAnswer();
                if (correct) {
                    totalCorrect++;
                } else {
                    totalWrong++;
                }
                int[] stat = perPlayer.computeIfAbsent(a.getPlayerId(), k -> new int[]{0, 0});
                if (correct) {
                    stat[0]++;
                } else {
                    stat[1]++;
                }
            }
        }

        List<PersistedPlayerStats> players = s.getPlayers().values().stream()
                .map(p -> {
                    int[] stat = perPlayer.getOrDefault(p.getId(), new int[]{0, 0});
                    return new PersistedPlayerStats(p.getId(), p.getName(), stat[0], stat[1]);
                })
                .toList();

        List<Instant> joinedAt = new ArrayList<>(s.getPlayerJoinedAt().values().stream()
                .filter(v -> v != null)
                .toList());

        PersistedSession persisted = new PersistedSession(
                s.getId(),
                s.getStatus().name(),
                s.getLanguage().name(),
                s.getLevel().name(),
                s.getOpenedAt(),
                s.getPlayers().size(),
                totalAnswers,
                totalCorrect,
                totalWrong,
                s.getGenerationModeUsed(),
                s.getOpenAiCallCount(),
                s.getEstimatedPromptTokens(),
                s.getEstimatedCompletionTokens(),
                s.getEstimatedTotalTokens(),
                s.getGenerationToFirstQuestionMs(),
                joinedAt,
                players
        );
        sessions.put(s.getId(), persisted);
        save();
    }

    private void load() {
        if (!Files.exists(dataPath)) {
            return;
        }
        try {
            Map<String, PersistedSession> loaded = objectMapper
                    .readerFor(new TypeReference<Map<String, PersistedSession>>() {})
                    .without(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
                    .readValue(dataPath.toFile());
            sessions.clear();
            sessions.putAll(loaded);
        } catch (IOException ignored) {
        }
    }

    private synchronized void save() {
        try {
            // Compact (pas pretty-print) : fichiers plus petits et écriture disque plus rapide sur create/join.
            objectMapper.writeValue(dataPath.toFile(), sessions);
        } catch (IOException ignored) {
        }
    }
}
