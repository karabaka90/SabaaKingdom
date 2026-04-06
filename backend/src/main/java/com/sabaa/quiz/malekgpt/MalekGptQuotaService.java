package com.sabaa.quiz.malekgpt;

import com.sabaa.quiz.auth.AppUserEntity;
import com.sabaa.quiz.auth.AppUserRepository;
import com.sabaa.quiz.auth.AuthUserType;
import com.sabaa.quiz.billing.BillingModels;
import com.sabaa.quiz.service.BillingStore;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Quotas journaliers MalekGPT : invité, utilisateur simple, école (avec palier offre / pack).
 */
@Service
public class MalekGptQuotaService {

    private static final String ROLE_APP_USER = "ROLE_APP_USER";
    private static final ZoneId ZONE = ZoneId.systemDefault();

    private final MalekGptProperties properties;
    private final AppUserRepository appUserRepository;
    private final BillingStore billingStore;

    /** Clé : préfixe + identifiant + date (yyyy-MM-dd) → compteur du jour. */
    private final ConcurrentHashMap<String, AtomicInteger> counts = new ConcurrentHashMap<>();

    public MalekGptQuotaService(
            MalekGptProperties properties,
            AppUserRepository appUserRepository,
            BillingStore billingStore
    ) {
        this.properties = properties;
        this.appUserRepository = appUserRepository;
        this.billingStore = billingStore;
    }

    public void enforce(HttpServletRequest request, Authentication authentication) {
        String today = LocalDate.now(ZONE).toString();
        evictStaleEntries(today);

        if (isAppJwtUser(authentication)) {
            String email = authentication.getName();
            AppUserEntity user = appUserRepository.findByEmailIgnoreCase(email.trim().toLowerCase())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session invalide."));
            int limit = resolveAuthenticatedLimit(user);
            String key = "u:" + user.getId() + ":" + today;
            consume(key, limit);
            return;
        }

        int limit = Math.max(0, properties.getDailyLimitGuest());
        String guestKey = resolveGuestKey(request);
        String key = "g:" + guestKey + ":" + today;
        consume(key, limit);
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

    private int resolveAuthenticatedLimit(AppUserEntity user) {
        if (user.getUserType() == AuthUserType.SIMPLE_USER) {
            return Math.max(0, properties.getDailyLimitSimpleUser());
        }
        if (user.getUserType() == AuthUserType.SCHOOL) {
            return resolveSchoolLimit(user);
        }
        return Math.max(0, properties.getDailyLimitSimpleUser());
    }

    /**
     * École : défaut {@link MalekGptProperties#getDailyLimitSchool()} ;
     * palier « offre » : {@link MalekGptProperties#getDailyLimitSchoolPremium()} si plan TEAM ou pack crédits L.
     */
    private int resolveSchoolLimit(AppUserEntity user) {
        String bid = user.getBillingAccountId();
        if (bid != null && !bid.isBlank()) {
            BillingModels.AccountState acc = billingStore.findAccount(bid.trim().toLowerCase());
            if (acc != null) {
                if (acc.getPlan() == BillingModels.PlanTier.TEAM) {
                    return Math.max(0, properties.getDailyLimitSchoolPremium());
                }
                String tier = acc.getCreditPackTier();
                if (tier != null && "L".equalsIgnoreCase(tier.trim())) {
                    return Math.max(0, properties.getDailyLimitSchoolPremium());
                }
            }
        }
        return Math.max(0, properties.getDailyLimitSchool());
    }

    private String resolveGuestKey(HttpServletRequest request) {
        String header = request.getHeader("X-Malek-Guest-Id");
        if (header != null && !header.isBlank()) {
            return sanitizeKeySegment(header.trim());
        }
        String ip = request.getRemoteAddr();
        if (ip == null || ip.isBlank()) {
            ip = "unknown";
        }
        return "ip:" + sanitizeKeySegment(ip);
    }

    private static String sanitizeKeySegment(String s) {
        return s.replace(':', '_').replace('\n', '_').replace('\r', '_');
    }

    private void consume(String key, int limit) {
        if (limit <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "MalekGPT : quota journalier non configuré."
            );
        }
        AtomicInteger n = counts.computeIfAbsent(key, k -> new AtomicInteger(0));
        synchronized (n) {
            if (n.get() >= limit) {
                throw new ResponseStatusException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "Quota journalier MalekGPT atteint (" + limit + " question(s) par jour). Revenez demain ou connectez-vous pour un plafond plus élevé."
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
}
