package com.sabaa.quiz.tassbi7.security;

import com.sabaa.quiz.tassbi7.Tassbi7Clock;
import com.sabaa.quiz.tassbi7.Tassbi7Properties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

/**
 * Session anonyme sans état serveur : cookie {@code v1.<id aléatoire>.<expiration>.<signature HMAC>}.
 * L'identifiant (128 bits aléatoires) n'est jamais choisi par le client ; toute altération invalide la signature.
 * La clé HMAC est dérivée avec une étiquette dédiée : elle n'est pas utilisable pour forger un JWT Sabaa.
 */
@Service
public class Tassbi7SessionService {

    private static final String VERSION = "v1";
    private static final String KEY_LABEL = "sabaa-tassbi7-anonymous-session-v1";
    private static final SecureRandom RNG = new SecureRandom();

    private final Tassbi7Properties props;
    private final Tassbi7Clock clock;
    private final SecretKeySpec key;

    public Tassbi7SessionService(
            Tassbi7Properties props,
            Tassbi7Clock clock,
            @Value("${app.auth.jwt-secret:}") String jwtSecret
    ) {
        this.props = props;
        this.clock = clock;
        String secret = props.getSessionSecret() == null || props.getSessionSecret().isBlank()
                ? jwtSecret
                : props.getSessionSecret();
        if (secret == null || secret.isBlank()) {
            byte[] random = new byte[32];
            RNG.nextBytes(random);
            secret = Base64.getEncoder().encodeToString(random); // sessions invalidées au redémarrage : acceptable en repli
        }
        this.key = new SecretKeySpec(hmac(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"), KEY_LABEL), "HmacSHA256");
    }

    public record VerifiedSession(String sessionId, Instant expiresAt) {
    }

    /** Émet un nouveau jeton de session. */
    public String issue() {
        byte[] id = new byte[16];
        RNG.nextBytes(id);
        return sign(Base64.getUrlEncoder().withoutPadding().encodeToString(id),
                clock.now().plus(Duration.ofDays(props.getSessionTtlDays())));
    }

    /** Ré-émet un jeton pour la même session avec une expiration repoussée. */
    public String renew(VerifiedSession session) {
        return sign(session.sessionId(), clock.now().plus(Duration.ofDays(props.getSessionTtlDays())));
    }

    public Optional<VerifiedSession> verify(String token) {
        if (token == null || token.length() > 200) {
            return Optional.empty();
        }
        String[] parts = token.split("\\.");
        if (parts.length != 4 || !VERSION.equals(parts[0])) {
            return Optional.empty();
        }
        String payload = parts[0] + "." + parts[1] + "." + parts[2];
        byte[] expected = hmac(key, payload);
        byte[] given;
        try {
            given = Base64.getUrlDecoder().decode(parts[3]);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        if (!MessageDigest.isEqual(expected, given)) {
            return Optional.empty();
        }
        try {
            Instant exp = Instant.ofEpochSecond(Long.parseLong(parts[2]));
            if (!exp.isAfter(clock.now())) {
                return Optional.empty();
            }
            return Optional.of(new VerifiedSession(parts[1], exp));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    /** Vrai si moins de la moitié de la durée de vie reste (renouvellement glissant). */
    public boolean needsRenewal(VerifiedSession s) {
        Duration remaining = Duration.between(clock.now(), s.expiresAt());
        return remaining.compareTo(Duration.ofDays(props.getSessionTtlDays()).dividedBy(2)) < 0;
    }

    public ResponseCookie cookie(String token) {
        return ResponseCookie.from(props.getCookieName(), token)
                .httpOnly(true)
                .secure(props.isCookieSecure())
                .sameSite(props.getCookieSameSite())
                .path("/api/tassbi7")
                .maxAge(Duration.ofDays(props.getSessionTtlDays()))
                .build();
    }

    private String sign(String sessionId, Instant exp) {
        String payload = VERSION + "." + sessionId + "." + exp.getEpochSecond();
        return payload + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(hmac(key, payload));
    }

    private static byte[] hmac(SecretKeySpec k, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(k);
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
