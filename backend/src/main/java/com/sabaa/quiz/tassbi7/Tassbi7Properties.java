package com.sabaa.quiz.tassbi7;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Configuration du module TASSBI7 (préfixe {@code app.tassbi7}).
 * Aucune valeur sensible n'est codée en dur : le secret de session retombe sur le secret JWT existant.
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.tassbi7")
public class Tassbi7Properties {

    /** Secret HMAC du cookie de session anonyme. Vide = dérivé de {@code app.auth.jwt-secret}. */
    private String sessionSecret = "";
    private String cookieName = "tassbi7_sid";
    /** Toujours true en production (HTTPS). */
    private boolean cookieSecure = true;
    /** Lax (même site / proxy) ou None (front et API sur des domaines distincts, ex. Render). */
    private String cookieSameSite = "Lax";
    private int sessionTtlDays = 90;

    /** Origines autorisées pour les requêtes d'écriture, CORS avec cookies et WebSocket. */
    private List<String> allowedOrigins = new ArrayList<>(List.of(
            "http://localhost:5173",
            "http://127.0.0.1:5173",
            "https://sabaakingdom.com",
            "https://www.sabaakingdom.com"
    ));

    private String defaultTimezone = "Europe/Paris";
    /** Un groupe sans activité depuis ce nombre de jours est supprimé. */
    private int groupInactivityDays = 30;
    private int maxGroupsPerSession = 5;
    private int maxMembersPerGroup = 50;
    private int maxBodyBytes = 8192;
    /** Plafond de comptage par dhikr et par jour (anti-aberration). */
    private int maxCountPerDhikr = 100_000;

    /** Derrière un reverse proxy de confiance (Render, nginx) : lire X-Forwarded-For pour le rate limiting. */
    private boolean trustForwardedFor = false;

    private int rateLimitIpPerMinute = 240;
    private int rateLimitSessionBootstrapPerMinute = 20;
    private int rateLimitCreateGroupPerHour = 10;
    private int rateLimitJoinPerHour = 30;
    private int rateLimitSyncPerMinute = 30;
}
