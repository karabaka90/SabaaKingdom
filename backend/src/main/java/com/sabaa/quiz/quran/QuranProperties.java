package com.sabaa.quiz.quran;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.quran")
public class QuranProperties {

    private boolean enabled = true;
    private boolean seedOnStartup = true;
    private String riwaya = "QALUN";
    private String seedResource = "quran/qaloon-full.json";
    private String whisperModel = "whisper-1";
    private String whisperLanguage = "ar";
    private long maxAudioBytes = 10_485_760L;
    private boolean removeHarakatDefault = true;
    private int minorWordDistance = 2;
    private int timeoutSeconds = 60;
    private int retryMaxAttempts = 3;
    private long retryBackoffMs = 1000L;
    private int dailyLimitGuest = 3;
    private int dailyLimitSimpleUser = 30;
    private int dailyLimitSchool = 60;
    private int maxVersesPerSession = 30;
    private int maxRecordingSeconds = 180;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isSeedOnStartup() {
        return seedOnStartup;
    }

    public void setSeedOnStartup(boolean seedOnStartup) {
        this.seedOnStartup = seedOnStartup;
    }

    public String getRiwaya() {
        return riwaya;
    }

    public void setRiwaya(String riwaya) {
        this.riwaya = riwaya;
    }

    public String getSeedResource() {
        return seedResource;
    }

    public void setSeedResource(String seedResource) {
        this.seedResource = seedResource;
    }

    public String getWhisperModel() {
        return whisperModel;
    }

    public void setWhisperModel(String whisperModel) {
        this.whisperModel = whisperModel;
    }

    public String getWhisperLanguage() {
        return whisperLanguage;
    }

    public void setWhisperLanguage(String whisperLanguage) {
        this.whisperLanguage = whisperLanguage;
    }

    public long getMaxAudioBytes() {
        return maxAudioBytes;
    }

    public void setMaxAudioBytes(long maxAudioBytes) {
        this.maxAudioBytes = Math.max(1, maxAudioBytes);
    }

    public boolean isRemoveHarakatDefault() {
        return removeHarakatDefault;
    }

    public void setRemoveHarakatDefault(boolean removeHarakatDefault) {
        this.removeHarakatDefault = removeHarakatDefault;
    }

    public int getMinorWordDistance() {
        return minorWordDistance;
    }

    public void setMinorWordDistance(int minorWordDistance) {
        this.minorWordDistance = Math.max(0, minorWordDistance);
    }

    public int getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public void setTimeoutSeconds(int timeoutSeconds) {
        this.timeoutSeconds = Math.max(5, timeoutSeconds);
    }

    public int getRetryMaxAttempts() {
        return retryMaxAttempts;
    }

    public void setRetryMaxAttempts(int retryMaxAttempts) {
        this.retryMaxAttempts = Math.max(1, retryMaxAttempts);
    }

    public long getRetryBackoffMs() {
        return retryBackoffMs;
    }

    public void setRetryBackoffMs(long retryBackoffMs) {
        this.retryBackoffMs = Math.max(0, retryBackoffMs);
    }

    public int getDailyLimitGuest() {
        return dailyLimitGuest;
    }

    public void setDailyLimitGuest(int dailyLimitGuest) {
        this.dailyLimitGuest = Math.max(0, dailyLimitGuest);
    }

    public int getDailyLimitSimpleUser() {
        return dailyLimitSimpleUser;
    }

    public void setDailyLimitSimpleUser(int dailyLimitSimpleUser) {
        this.dailyLimitSimpleUser = Math.max(0, dailyLimitSimpleUser);
    }

    public int getDailyLimitSchool() {
        return dailyLimitSchool;
    }

    public void setDailyLimitSchool(int dailyLimitSchool) {
        this.dailyLimitSchool = Math.max(0, dailyLimitSchool);
    }

    public int getMaxVersesPerSession() {
        return maxVersesPerSession;
    }

    public void setMaxVersesPerSession(int maxVersesPerSession) {
        this.maxVersesPerSession = Math.max(1, maxVersesPerSession);
    }

    public int getMaxRecordingSeconds() {
        return maxRecordingSeconds;
    }

    public void setMaxRecordingSeconds(int maxRecordingSeconds) {
        this.maxRecordingSeconds = Math.max(1, maxRecordingSeconds);
    }
}
