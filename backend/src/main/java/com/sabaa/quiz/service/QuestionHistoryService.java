package com.sabaa.quiz.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class QuestionHistoryService {

    private static final int KEEP_MAX_PER_BUCKET = 400;
    private static final int KEEP_DAYS = 30;

    private final ObjectMapper objectMapper;
    private final Path storagePath;
    private final Map<String, List<HistoryEntry>> buckets = new HashMap<>();

    public QuestionHistoryService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.storagePath = Paths.get(System.getProperty("user.home"), ".sabaa-question-history.json");
        load();
    }

    public synchronized boolean isRecentlyUsed(String bucket, String fingerprint) {
        prune(bucket);
        List<HistoryEntry> entries = buckets.getOrDefault(bucket, List.of());
        return entries.stream().anyMatch(e -> e.fingerprint().equals(fingerprint));
    }

    public synchronized boolean isUsedInRecentWindow(String bucket, String fingerprint, int lastN) {
        prune(bucket);
        List<HistoryEntry> entries = buckets.getOrDefault(bucket, List.of());
        int from = Math.max(0, entries.size() - Math.max(1, lastN));
        for (int i = from; i < entries.size(); i++) {
            if (entries.get(i).fingerprint().equals(fingerprint)) {
                return true;
            }
        }
        return false;
    }

    public synchronized List<String> recentFingerprints(String bucket, int lastN) {
        prune(bucket);
        List<HistoryEntry> entries = buckets.getOrDefault(bucket, List.of());
        int from = Math.max(0, entries.size() - Math.max(1, lastN));
        List<String> out = new ArrayList<>();
        for (int i = from; i < entries.size(); i++) {
            out.add(entries.get(i).fingerprint());
        }
        return out;
    }

    public synchronized void markUsed(String bucket, String fingerprint) {
        prune(bucket);
        List<HistoryEntry> entries = new ArrayList<>(buckets.getOrDefault(bucket, List.of()));
        entries.add(new HistoryEntry(fingerprint, Instant.now().toString()));
        if (entries.size() > KEEP_MAX_PER_BUCKET) {
            entries = entries.subList(entries.size() - KEEP_MAX_PER_BUCKET, entries.size());
        }
        buckets.put(bucket, entries);
        save();
    }

    private void prune(String bucket) {
        List<HistoryEntry> entries = new ArrayList<>(buckets.getOrDefault(bucket, List.of()));
        Instant cutoff = Instant.now().minus(KEEP_DAYS, ChronoUnit.DAYS);
        entries.removeIf(e -> {
            try {
                return Instant.parse(e.usedAt()).isBefore(cutoff);
            } catch (Exception ex) {
                return true;
            }
        });
        buckets.put(bucket, entries);
    }

    private void load() {
        try {
            if (!Files.exists(storagePath)) {
                return;
            }
            Map<String, List<HistoryEntry>> loaded = objectMapper.readValue(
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

    private record HistoryEntry(String fingerprint, String usedAt) {
    }
}
