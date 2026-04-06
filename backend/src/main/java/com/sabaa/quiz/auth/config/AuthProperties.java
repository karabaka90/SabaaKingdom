package com.sabaa.quiz.auth.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "app.auth")
public class AuthProperties {

    /** Secret HS256 — min. 32 caractères en prod (variable JWT_SECRET). */
    private String jwtSecret = "dev-only-change-me-use-JWT_SECRET-env-32chars-min!";

    private long jwtExpirationMs = 86_400_000L;

    /** Durée de validité du code e-mail (minutes). */
    private int verificationCodeTtlMinutes = 20;

    /** Si false ou SMTP non configuré, le code est seulement loggé (logs serveur). */
    private boolean mailEnabled = true;
}
