package com.sabaa.quiz.quran;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
public class QuranSettingsStore {

    static class QuranSettingsSnapshot {
        public Integer dailyLimitGuest;
        public Integer dailyLimitSimpleUser;
        public Integer dailyLimitSchool;
        public Integer maxVersesPerSession;
        public Integer maxRecordingSeconds;
    }

    private final ObjectMapper objectMapper;
    private final Path dataPath;
    private QuranSettingsSnapshot snapshot = new QuranSettingsSnapshot();

    public QuranSettingsStore(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.dataPath = Paths.get(System.getProperty("user.home"), ".sabaa-quran-settings.json");
        load();
    }

    public synchronized QuranSettingsSnapshot snapshot() {
        QuranSettingsSnapshot copy = new QuranSettingsSnapshot();
        copy.dailyLimitGuest = snapshot.dailyLimitGuest;
        copy.dailyLimitSimpleUser = snapshot.dailyLimitSimpleUser;
        copy.dailyLimitSchool = snapshot.dailyLimitSchool;
        copy.maxVersesPerSession = snapshot.maxVersesPerSession;
        copy.maxRecordingSeconds = snapshot.maxRecordingSeconds;
        return copy;
    }

    public synchronized void update(
            Integer dailyLimitGuest,
            Integer dailyLimitSimpleUser,
            Integer dailyLimitSchool,
            Integer maxVersesPerSession,
            Integer maxRecordingSeconds
    ) {
        if (dailyLimitGuest != null) {
            snapshot.dailyLimitGuest = Math.max(0, dailyLimitGuest);
        }
        if (dailyLimitSimpleUser != null) {
            snapshot.dailyLimitSimpleUser = Math.max(0, dailyLimitSimpleUser);
        }
        if (dailyLimitSchool != null) {
            snapshot.dailyLimitSchool = Math.max(0, dailyLimitSchool);
        }
        if (maxVersesPerSession != null) {
            snapshot.maxVersesPerSession = Math.max(1, maxVersesPerSession);
        }
        if (maxRecordingSeconds != null) {
            snapshot.maxRecordingSeconds = Math.max(1, maxRecordingSeconds);
        }
        save();
    }

    private void load() {
        if (!Files.exists(dataPath)) {
            return;
        }
        try {
            QuranSettingsSnapshot loaded = objectMapper.readValue(dataPath.toFile(), QuranSettingsSnapshot.class);
            if (loaded != null) {
                snapshot = loaded;
            }
        } catch (IOException ignored) {
        }
    }

    private synchronized void save() {
        try {
            objectMapper.writeValue(dataPath.toFile(), snapshot);
        } catch (IOException ignored) {
        }
    }
}
