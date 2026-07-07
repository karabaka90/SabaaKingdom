package com.sabaa.quiz.quran;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sabaa.quiz.dto.ApiDtos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class QuranSettingsServiceTest {

    @Test
    void updateOverridesBootstrapDefaults(@TempDir Path tempDir) {
        System.setProperty("user.home", tempDir.toString());

        QuranProperties bootstrap = new QuranProperties();
        bootstrap.setDailyLimitGuest(3);
        bootstrap.setDailyLimitSimpleUser(30);
        bootstrap.setDailyLimitSchool(60);
        bootstrap.setMaxVersesPerSession(30);

        QuranSettingsStore store = new QuranSettingsStore(new ObjectMapper());
        QuranSettingsService service = new QuranSettingsService(bootstrap, store);

        assertEquals(3, service.getDailyLimitGuest());

        ApiDtos.UpdateQuranSettingsRequest request = new ApiDtos.UpdateQuranSettingsRequest();
        request.setDailyLimitGuest(5);
        request.setDailyLimitSimpleUser(40);
        request.setMaxRecordingSeconds(120);
        service.update(request);

        assertEquals(5, service.getDailyLimitGuest());
        assertEquals(40, service.getDailyLimitSimpleUser());
        assertEquals(60, service.getDailyLimitSchool());
        assertEquals(30, service.getMaxVersesPerSession());
        assertEquals(120, service.getMaxRecordingSeconds());
    }
}
