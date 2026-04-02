package com.sabaa.quiz.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class ClaimService {

    public record ClaimState(
            String id,
            String sessionId,
            String playerId,
            String playerName,
            String questionId,
            String questionText,
            String userSelectedAnswer,
            String siteCorrectAnswer,
            List<String> otherChoices,
            String message,
            boolean read,
            Instant createdAt
    ) {}

    private final ObjectMapper objectMapper;
    private final Path dataPath;
    private final List<ClaimState> claims = new CopyOnWriteArrayList<>();

    public ClaimService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.dataPath = Paths.get(System.getProperty("user.home"), ".sabaa-claims.json");
        load();
    }

    public synchronized ClaimState submit(
            String sessionId,
            String playerId,
            String playerName,
            String questionId,
            String questionText,
            String userSelectedAnswer,
            String siteCorrectAnswer,
            List<String> otherChoices,
            String message
    ) {
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("Session invalide.");
        }
        if (playerName == null || playerName.isBlank()) {
            throw new IllegalArgumentException("Nom joueur obligatoire.");
        }
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Merci d'ajouter une remarque.");
        }
        if (questionText == null || questionText.isBlank()) {
            throw new IllegalArgumentException("Question manquante.");
        }
        if (userSelectedAnswer == null || userSelectedAnswer.isBlank()) {
            throw new IllegalArgumentException("Reponse joueur manquante.");
        }
        if (siteCorrectAnswer == null || siteCorrectAnswer.isBlank()) {
            throw new IllegalArgumentException("Bonne reponse du site manquante.");
        }
        if (otherChoices == null || otherChoices.size() != 3) {
            throw new IllegalArgumentException("Les 3 autres choix sont obligatoires.");
        }
        String normalized = message.trim();
        if (normalized.length() > 160) {
            throw new IllegalArgumentException("La remarque doit rester courte (160 caracteres max).");
        }
        ClaimState created = new ClaimState(
                UUID.randomUUID().toString(),
                sessionId.trim(),
                playerId == null ? "" : playerId.trim(),
                playerName.trim(),
                questionId == null ? "" : questionId.trim(),
                questionText.trim(),
                userSelectedAnswer.trim(),
                siteCorrectAnswer.trim(),
                otherChoices.stream().map(v -> v == null ? "" : v.trim()).toList(),
                normalized,
                false,
                Instant.now()
        );
        claims.add(created);
        save();
        return created;
    }

    public List<ClaimState> findAll() {
        return claims.stream()
                .sorted(Comparator.comparing(ClaimState::createdAt).reversed())
                .toList();
    }

    public long unreadCount() {
        return claims.stream().filter(c -> !c.read()).count();
    }

    public synchronized void markRead(String claimId) {
        if (claimId == null || claimId.isBlank()) {
            throw new IllegalArgumentException("Reclamation invalide.");
        }
        List<ClaimState> next = new ArrayList<>();
        boolean found = false;
        for (ClaimState c : claims) {
            if (c.id().equals(claimId)) {
                found = true;
                next.add(new ClaimState(
                        c.id(),
                        c.sessionId(),
                        c.playerId(),
                        c.playerName(),
                        c.questionId(),
                        c.questionText(),
                        c.userSelectedAnswer(),
                        c.siteCorrectAnswer(),
                        c.otherChoices(),
                        c.message(),
                        true,
                        c.createdAt()
                ));
            } else {
                next.add(c);
            }
        }
        if (!found) {
            throw new IllegalArgumentException("Reclamation introuvable.");
        }
        claims.clear();
        claims.addAll(next);
        save();
    }

    private void load() {
        if (!Files.exists(dataPath)) {
            return;
        }
        try {
            List<ClaimState> loaded = objectMapper.readValue(dataPath.toFile(), new TypeReference<>() {});
            claims.clear();
            claims.addAll(loaded);
        } catch (IOException ignored) {
        }
    }

    private synchronized void save() {
        try {
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(dataPath.toFile(), claims);
        } catch (IOException ignored) {
        }
    }
}
