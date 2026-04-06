package com.sabaa.quiz.malekgpt;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.malekgpt")
public class MalekGptProperties {

    private boolean enabled = true;
    private boolean ingestOnStartup = true;
    private int topK = 8;
    /** 0 = pas de filtre de score (recommandé par défaut). */
    private double minScore = 0;
    private String embeddingModel = "text-embedding-3-small";
    private String chatModel = "gpt-4o-mini";
    private double chatTemperature = 0.2;
    /** Limite appels embeddings OpenAI (tokens max ~300k / requête) : petits lots. */
    private int embeddingMaxSegmentsPerBatch = 24;
    /** Réponses identiques (question normalisée) — désactiver avec 0. */
    private int responseCacheMaxEntries = 256;

    /** Invité (sans JWT) : questions MalekGPT par jour. */
    private int dailyLimitGuest = 3;
    /** Compte SIMPLE_USER. */
    private int dailyLimitSimpleUser = 10;
    /** Compte école (SCHOOL), hors offre premium. */
    private int dailyLimitSchool = 20;
    /** École avec plan TEAM ou pack crédits L (modifiable). */
    private int dailyLimitSchoolPremium = 50;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isIngestOnStartup() {
        return ingestOnStartup;
    }

    public void setIngestOnStartup(boolean ingestOnStartup) {
        this.ingestOnStartup = ingestOnStartup;
    }

    public int getTopK() {
        return topK;
    }

    public void setTopK(int topK) {
        this.topK = topK;
    }

    public double getMinScore() {
        return minScore;
    }

    public void setMinScore(double minScore) {
        this.minScore = minScore;
    }

    public String getEmbeddingModel() {
        return embeddingModel;
    }

    public void setEmbeddingModel(String embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    public String getChatModel() {
        return chatModel;
    }

    public void setChatModel(String chatModel) {
        this.chatModel = chatModel;
    }

    public double getChatTemperature() {
        return chatTemperature;
    }

    public void setChatTemperature(double chatTemperature) {
        this.chatTemperature = chatTemperature;
    }

    public int getEmbeddingMaxSegmentsPerBatch() {
        return embeddingMaxSegmentsPerBatch;
    }

    public void setEmbeddingMaxSegmentsPerBatch(int embeddingMaxSegmentsPerBatch) {
        this.embeddingMaxSegmentsPerBatch = Math.max(1, embeddingMaxSegmentsPerBatch);
    }

    public int getResponseCacheMaxEntries() {
        return responseCacheMaxEntries;
    }

    public void setResponseCacheMaxEntries(int responseCacheMaxEntries) {
        this.responseCacheMaxEntries = responseCacheMaxEntries;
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

    public int getDailyLimitSchoolPremium() {
        return dailyLimitSchoolPremium;
    }

    public void setDailyLimitSchoolPremium(int dailyLimitSchoolPremium) {
        this.dailyLimitSchoolPremium = Math.max(0, dailyLimitSchoolPremium);
    }
}
