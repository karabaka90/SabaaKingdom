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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class GeneratedQuestionBankService {

    private static final int MAX_PER_BUCKET = 600;

    private final ObjectMapper objectMapper;
    private final Path storagePath;
    private final Map<String, List<GeneratedEntry>> buckets = new HashMap<>();

    public GeneratedQuestionBankService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.storagePath = Paths.get(System.getProperty("user.home"), ".sabaa-generated-bank.json");
        load();
    }

    public synchronized List<GeneratedEntry> list(String bucket) {
        return new ArrayList<>(buckets.getOrDefault(bucket, List.of()));
    }

    public synchronized boolean containsSignature(String bucket, String signature) {
        return buckets.getOrDefault(bucket, List.of())
                .stream()
                .anyMatch(e -> e.signature().equals(signature));
    }

    public synchronized void addIfNew(String bucket, String signature, String question, List<String> choices, int correctIndex) {
        List<GeneratedEntry> entries = new ArrayList<>(buckets.getOrDefault(bucket, List.of()));
        boolean exists = entries.stream().anyMatch(e -> e.signature().equals(signature));
        if (exists) {
            return;
        }
        entries.add(new GeneratedEntry(signature, question, choices, correctIndex, Instant.now().toString()));
        if (entries.size() > MAX_PER_BUCKET) {
            entries = entries.subList(entries.size() - MAX_PER_BUCKET, entries.size());
        }
        buckets.put(bucket, entries);
        save();
    }

    private void load() {
        try {
            if (!Files.exists(storagePath)) {
                return;
            }
            Map<String, List<GeneratedEntry>> loaded = objectMapper.readValue(
                    Files.readString(storagePath),
                    new TypeReference<>() {
                    }
            );
            buckets.clear();
            buckets.putAll(loaded);
        } catch (Exception ignored) {
            buckets.clear();
        }
    }

    private void save() {
        try {
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(storagePath.toFile(), buckets);
        } catch (IOException ignored) {
            // Best-effort persistence only.
        }
    }

    public record GeneratedEntry(
            String signature,
            String question,
            List<String> choices,
            int correctIndex,
            String createdAt
    ) {
    }
}
