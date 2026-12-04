package com.sabaa.quiz.tassbi7.security;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limiteur à fenêtre fixe, en mémoire (aucune infrastructure supplémentaire : pas de Redis).
 * Suffisant pour une instance unique ; à remplacer par un store partagé si l'API est répliquée.
 */
@Component
public class Tassbi7RateLimiter {

    private record Window(long startMs, int count) {
    }

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public boolean tryAcquire(String key, int limit, Duration window) {
        long now = System.currentTimeMillis();
        long windowMs = window.toMillis();
        boolean[] allowed = {false};
        windows.compute(key + "|" + windowMs, (k, w) -> {
            if (w == null || now - w.startMs() >= windowMs) {
                allowed[0] = limit > 0;
                return new Window(now, 1);
            }
            if (w.count() < limit) {
                allowed[0] = true;
                return new Window(w.startMs(), w.count() + 1);
            }
            return w;
        });
        return allowed[0];
    }

    /** Évite la croissance mémoire : supprime les fenêtres de plus de 2 h. */
    @Scheduled(fixedDelay = 300_000)
    public void evictStale() {
        long cutoff = System.currentTimeMillis() - Duration.ofHours(2).toMillis();
        windows.entrySet().removeIf(e -> e.getValue().startMs() < cutoff);
    }

    /** Réservé aux tests. */
    public void reset() {
        windows.clear();
    }
}
