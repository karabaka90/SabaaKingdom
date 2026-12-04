package com.sabaa.quiz.tassbi7.security;

import com.sabaa.quiz.tassbi7.Tassbi7Properties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Filtre unique du module (volontairement NON déclaré comme bean : il n'est branché que dans la chaîne
 * {@code /api/tassbi7/**}, sans effet sur Yomna, les quiz ou les académies).
 * <ol>
 *   <li>limitation de débit par IP ;</li>
 *   <li>requêtes d'écriture : taille bornée, en-tête personnalisé obligatoire et origine autorisée (protection CSRF
 *       adaptée à un cookie de session : une page tierce ne peut ni envoyer l'en-tête sans preflight CORS, ni
 *       présenter une origine autorisée) ;</li>
 *   <li>authentification par cookie de session signé, avec renouvellement glissant ;</li>
 *   <li>limitation de débit par session selon le point d'entrée.</li>
 * </ol>
 */
public class Tassbi7AccessFilter extends OncePerRequestFilter {

    public static final String CLIENT_HEADER = "X-Tassbi7-Client";
    public static final String CLIENT_HEADER_VALUE = "web";
    public static final String SESSION_ATTRIBUTE = "tassbi7.sessionId";
    public static final String AUTHORITY = "TASSBI7_SESSION";

    private static final Set<String> UNSAFE = Set.of("POST", "PUT", "PATCH", "DELETE");

    private final Tassbi7SessionService sessions;
    private final Tassbi7RateLimiter limiter;
    private final Tassbi7Properties props;
    private final Set<String> allowedOrigins;

    public Tassbi7AccessFilter(Tassbi7SessionService sessions, Tassbi7RateLimiter limiter, Tassbi7Properties props) {
        this.sessions = sessions;
        this.limiter = limiter;
        this.props = props;
        this.allowedOrigins = props.getAllowedOrigins().stream()
                .map(Tassbi7AccessFilter::normalizeOrigin)
                .collect(Collectors.toUnmodifiableSet());
    }

    /** Les préflights CORS ne portent ni cookie ni en-tête personnalisé. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return HttpMethod.OPTIONS.matches(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String ip = clientIp(req);
        if (!limiter.tryAcquire("ip:" + ip, props.getRateLimitIpPerMinute(), Duration.ofMinutes(1))) {
            reject(res, 429, "RATE_LIMITED");
            return;
        }

        String method = req.getMethod();
        String path = req.getRequestURI();

        if (UNSAFE.contains(method)) {
            long len = req.getContentLengthLong();
            if (len > props.getMaxBodyBytes() || (len < 0 && req.getHeader(HttpHeaders.TRANSFER_ENCODING) != null)) {
                reject(res, 413, "PAYLOAD_TOO_LARGE");
                return;
            }
            if (!CLIENT_HEADER_VALUE.equals(req.getHeader(CLIENT_HEADER)) || !originAllowed(req)) {
                reject(res, 403, "FORBIDDEN_ORIGIN");
                return;
            }
        }

        var verified = readSession(req);
        if (verified != null) {
            req.setAttribute(SESSION_ATTRIBUTE, verified.sessionId());
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                    verified.sessionId(), null, List.of(new SimpleGrantedAuthority(AUTHORITY))));
            if (sessions.needsRenewal(verified)) {
                res.addHeader(HttpHeaders.SET_COOKIE, sessions.cookie(sessions.renew(verified)).toString());
            }
        }

        if (!endpointLimitsOk(method, path, ip, verified == null ? null : verified.sessionId())) {
            reject(res, 429, "RATE_LIMITED");
            return;
        }
        chain.doFilter(req, res);
    }

    private boolean endpointLimitsOk(String method, String path, String ip, String sessionId) {
        String who = sessionId != null ? "s:" + sessionId : "i:" + ip;
        if ("POST".equals(method)) {
            if (path.endsWith("/session")) {
                return limiter.tryAcquire("boot:" + ip, props.getRateLimitSessionBootstrapPerMinute(), Duration.ofMinutes(1));
            }
            if (path.endsWith("/groups")) {
                return limiter.tryAcquire("create:" + who, props.getRateLimitCreateGroupPerHour(), Duration.ofHours(1))
                        && limiter.tryAcquire("create-ip:" + ip, props.getRateLimitCreateGroupPerHour() * 2, Duration.ofHours(1));
            }
            if (path.endsWith("/groups/join")) {
                return limiter.tryAcquire("join:" + who, props.getRateLimitJoinPerHour(), Duration.ofHours(1))
                        && limiter.tryAcquire("join-ip:" + ip, props.getRateLimitJoinPerHour() * 2, Duration.ofHours(1));
            }
            if (path.endsWith("/counts/sync")) {
                return limiter.tryAcquire("sync:" + who, props.getRateLimitSyncPerMinute(), Duration.ofMinutes(1));
            }
        }
        return true;
    }

    private Tassbi7SessionService.VerifiedSession readSession(HttpServletRequest req) {
        Cookie[] cookies = req.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie c : cookies) {
            if (props.getCookieName().equals(c.getName())) {
                return sessions.verify(c.getValue()).orElse(null);
            }
        }
        return null;
    }

    private boolean originAllowed(HttpServletRequest req) {
        String origin = req.getHeader(HttpHeaders.ORIGIN);
        if (origin == null || origin.isBlank() || "null".equals(origin)) {
            String referer = req.getHeader(HttpHeaders.REFERER);
            if (referer == null || referer.isBlank()) {
                return false;
            }
            try {
                URI u = URI.create(referer);
                origin = u.getScheme() + "://" + u.getAuthority();
            } catch (IllegalArgumentException e) {
                return false;
            }
        }
        return allowedOrigins.contains(normalizeOrigin(origin));
    }

    private String clientIp(HttpServletRequest req) {
        if (props.isTrustForwardedFor()) {
            String xff = req.getHeader("X-Forwarded-For");
            if (xff != null && !xff.isBlank()) {
                String[] parts = xff.split(",");
                // dernier saut ajouté par le proxy de confiance : non falsifiable par le client
                return parts[parts.length - 1].trim();
            }
        }
        return req.getRemoteAddr();
    }

    private static String normalizeOrigin(String o) {
        String s = o.trim().toLowerCase(Locale.ROOT);
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }

    private static void reject(HttpServletResponse res, int status, String code) throws IOException {
        res.setStatus(status);
        if (status == 429) {
            res.setHeader(HttpHeaders.RETRY_AFTER, "30");
        }
        res.setContentType("application/json");
        res.setCharacterEncoding("UTF-8");
        res.getWriter().write("{\"code\":\"" + code + "\"}");
    }
}
