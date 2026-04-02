package com.sabaa.quiz.service;

import com.sabaa.quiz.model.GameEnums;
import com.sabaa.quiz.model.SessionModels.SessionState;
import com.sabaa.quiz.store.InMemorySessionStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;

@Service
public class SessionCleanupService {

    private final InMemorySessionStore sessionStore;
    private final DashboardPersistenceService dashboardPersistenceService;
    private final long waitingTtlMinutes;
    private final long runningTtlMinutes;

    public SessionCleanupService(
            InMemorySessionStore sessionStore,
            DashboardPersistenceService dashboardPersistenceService,
            @Value("${app.session-cleanup.waiting-ttl-minutes:30}") long waitingTtlMinutes,
            @Value("${app.session-cleanup.running-ttl-minutes:60}") long runningTtlMinutes
    ) {
        this.sessionStore = sessionStore;
        this.dashboardPersistenceService = dashboardPersistenceService;
        this.waitingTtlMinutes = Math.max(5, waitingTtlMinutes);
        this.runningTtlMinutes = Math.max(10, runningTtlMinutes);
    }

    @Scheduled(fixedDelayString = "${app.session-cleanup.fixed-delay-ms:60000}")
    public void cleanupInactiveSessions() {
        Instant now = Instant.now();
        Map<String, SessionState> all = sessionStore.findAll();
        for (SessionState s : all.values()) {
            if (s == null || s.getStatus() == null) {
                continue;
            }
            Instant lastActivity = s.getLastActivityAt() != null ? s.getLastActivityAt() : s.getOpenedAt();
            if (lastActivity == null) {
                continue;
            }
            long ttlMin = switch (s.getStatus()) {
                case WAITING -> waitingTtlMinutes;
                case RUNNING -> runningTtlMinutes;
                default -> -1;
            };
            if (ttlMin < 0) {
                continue;
            }
            Instant expiry = lastActivity.plusSeconds(ttlMin * 60);
            if (!now.isBefore(expiry)) {
                s.setStatus(GameEnums.SessionStatus.FINISHED);
                dashboardPersistenceService.upsertFromSession(s);
                sessionStore.removeById(s.getId());
            }
        }
    }
}
