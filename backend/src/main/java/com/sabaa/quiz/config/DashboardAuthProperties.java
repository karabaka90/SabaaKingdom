package com.sabaa.quiz.config;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * Identifiants HTTP Basic pour le dashboard admin et la page {@code /db}.
 * Variables d’environnement : {@code ADMIN_USERNAME}, {@code ADMIN_PASSWORD}.
 * <p>
 * Si {@code ADMIN_PASSWORD} ou {@code ADMIN_USERNAME} est défini à une chaîne vide dans
 * l’environnement, Spring injecte une chaîne vide (pas le défaut YAML) : on rétablit alors
 * les valeurs par défaut pour éviter un accès sans mot de passe réel.
 */
@Data
@ConfigurationProperties(prefix = "app.dashboard")
public class DashboardAuthProperties {

    private String username = "admin";

    private String password = "changeme";

    @PostConstruct
    public void normalize() {
        if (username != null) {
            username = username.trim();
        }
        if (password != null) {
            password = password.trim();
        }
        if (!StringUtils.hasText(username)) {
            username = "admin";
        }
        if (!StringUtils.hasText(password)) {
            password = "changeme";
        }
    }
}
