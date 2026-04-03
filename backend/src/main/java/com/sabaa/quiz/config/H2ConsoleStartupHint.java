package com.sabaa.quiz.config;

import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

/**
 * Affiche au démarrage le lien exact de la console H2 et l’URL JDBC à coller (évite les erreurs de chemin
 * {@code user.home} ou de port).
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "spring.h2.console.enabled", havingValue = "true")
public class H2ConsoleStartupHint {

    private final DataSource dataSource;
    private final Environment environment;

    public H2ConsoleStartupHint(DataSource dataSource, Environment environment) {
        this.dataSource = dataSource;
        this.environment = environment;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        String port = environment.getProperty("local.server.port");
        if (port == null || port.isBlank()) {
            port = environment.getProperty("server.port", "8080");
        }
        String jdbcUrl = "(voir configuration datasource)";
        if (dataSource instanceof HikariDataSource hk) {
            jdbcUrl = hk.getJdbcUrl();
        }
        log.info("""
                \n--- H2 (dev) ---
                Console navigateur : http://127.0.0.1:{}/h2-console
                (via Vite : http://localhost:5173/h2-console si proxy 8080 actif)
                Coller dans « JDBC URL » : {}
                User Name : sa
                Password : (vide)
                ----------------\n""", port, jdbcUrl);
    }
}
