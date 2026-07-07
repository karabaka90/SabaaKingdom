package com.sabaa.quiz.quran;

import com.sabaa.quiz.auth.AppUserEntity;
import com.sabaa.quiz.auth.AppUserRepository;
import com.sabaa.quiz.auth.AuthUserType;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class QuranQuotaService {

    private static final String ROLE_APP_USER = "ROLE_APP_USER";
    private static final ZoneId ZONE = ZoneId.systemDefault();

    private final QuranSettingsService settingsService;
    private final AppUserRepository appUserRepository;
    private final ConcurrentHashMap<String, AtomicInteger> counts = new ConcurrentHashMap<>();

    public QuranQuotaService(QuranSettingsService settingsService, AppUserRepository appUserRepository) {
        this.settingsService = settingsService;
        this.appUserRepository = appUserRepository;
    }

    public void enforce(HttpServletRequest request, Authentication authentication) {
        String today = LocalDate.now(ZONE).toString();
        evictStaleEntries(today);

        if (isAppJwtUser(authentication)) {
            AppUserEntity user = appUserRepository.findByEmailIgnoreCase(authentication.getName().trim().toLowerCase())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session invalide."));
            int limit = user.getUserType() == AuthUserType.SCHOOL
                    ? settingsService.getDailyLimitSchool()
                    : settingsService.getDailyLimitSimpleUser();
            consume("u:" + user.getId() + ":" + today, limit);
            return;
        }

        int limit = Math.max(0, settingsService.getDailyLimitGuest());
        String guestKey = resolveGuestKey(request);
        consume("g:" + guestKey + ":" + today, limit);
    }

    public Optional<AppUserEntity> resolveUser(Authentication authentication) {
        if (!isAppJwtUser(authentication)) {
            return Optional.empty();
        }
        return appUserRepository.findByEmailIgnoreCase(authentication.getName().trim().toLowerCase());
    }

    public String resolveGuestKey(HttpServletRequest request) {
        String header = request.getHeader("X-Quran-Guest-Id");
        if (header != null && !header.isBlank()) {
            return sanitize(header.trim());
        }
        String ip = request.getRemoteAddr();
        return "ip:" + sanitize(ip != null ? ip : "unknown");
    }

    private boolean isAppJwtUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }
        if (authentication instanceof AnonymousAuthenticationToken) {
            return false;
        }
        for (GrantedAuthority a : authentication.getAuthorities()) {
            if (ROLE_APP_USER.equals(a.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    private void consume(String key, int limit) {
        if (limit <= 0) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Quota Quran non configuré.");
        }
        AtomicInteger n = counts.computeIfAbsent(key, k -> new AtomicInteger(0));
        synchronized (n) {
            if (n.get() >= limit) {
                throw new ResponseStatusException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "Quota journalier atteint (" + limit + " récitations par jour)."
                );
            }
            n.incrementAndGet();
        }
    }

    private void evictStaleEntries(String today) {
        if (counts.size() < 5000) {
            return;
        }
        counts.keySet().removeIf(k -> !k.endsWith(":" + today));
    }

    private static String sanitize(String s) {
        return s.replace(':', '_').replace('\n', '_').replace('\r', '_');
    }
}
