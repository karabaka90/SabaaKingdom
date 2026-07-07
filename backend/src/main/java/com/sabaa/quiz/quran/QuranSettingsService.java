package com.sabaa.quiz.quran;

import com.sabaa.quiz.dto.ApiDtos;
import org.springframework.stereotype.Service;

@Service
public class QuranSettingsService {

    private final QuranProperties bootstrap;
    private final QuranSettingsStore store;

    public QuranSettingsService(QuranProperties bootstrap, QuranSettingsStore store) {
        this.bootstrap = bootstrap;
        this.store = store;
    }

    public int getDailyLimitGuest() {
        Integer v = store.snapshot().dailyLimitGuest;
        return v != null ? v : bootstrap.getDailyLimitGuest();
    }

    public int getDailyLimitSimpleUser() {
        Integer v = store.snapshot().dailyLimitSimpleUser;
        return v != null ? v : bootstrap.getDailyLimitSimpleUser();
    }

    public int getDailyLimitSchool() {
        Integer v = store.snapshot().dailyLimitSchool;
        return v != null ? v : bootstrap.getDailyLimitSchool();
    }

    public int getMaxVersesPerSession() {
        Integer v = store.snapshot().maxVersesPerSession;
        return v != null ? v : bootstrap.getMaxVersesPerSession();
    }

    public int getMaxRecordingSeconds() {
        Integer v = store.snapshot().maxRecordingSeconds;
        return v != null ? v : bootstrap.getMaxRecordingSeconds();
    }

    public com.sabaa.quiz.quran.dto.QuranConfigDto publicConfig() {
        return new com.sabaa.quiz.quran.dto.QuranConfigDto(
                getMaxRecordingSeconds(),
                getMaxVersesPerSession(),
                QuranRiwaya.ALL,
                bootstrap.getRiwaya() != null && !bootstrap.getRiwaya().isBlank()
                        ? QuranRiwaya.normalize(bootstrap.getRiwaya())
                        : QuranRiwaya.QALUN
        );
    }

    public ApiDtos.QuranSettingsView currentSettings() {
        return ApiDtos.QuranSettingsView.builder()
                .enabled(bootstrap.isEnabled())
                .riwaya(bootstrap.getRiwaya())
                .dailyLimitGuest(getDailyLimitGuest())
                .dailyLimitSimpleUser(getDailyLimitSimpleUser())
                .dailyLimitSchool(getDailyLimitSchool())
                .maxVersesPerSession(getMaxVersesPerSession())
                .maxRecordingSeconds(getMaxRecordingSeconds())
                .build();
    }

    public void update(ApiDtos.UpdateQuranSettingsRequest request) {
        store.update(
                request.getDailyLimitGuest(),
                request.getDailyLimitSimpleUser(),
                request.getDailyLimitSchool(),
                request.getMaxVersesPerSession(),
                request.getMaxRecordingSeconds()
        );
    }
}
