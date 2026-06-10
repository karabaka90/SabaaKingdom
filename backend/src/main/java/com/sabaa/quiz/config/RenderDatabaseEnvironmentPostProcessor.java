package com.sabaa.quiz.config;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Converts Render-style {@code DATABASE_URL} ({@code postgres://user:pass@host:port/db}) into
 * {@code spring.datasource.*} so Hikari receives a valid JDBC URL. Render injects this when a
 * Postgres instance is linked; it avoids mis-setting {@code POSTGRES_HOST} to a full URL.
 */
public class RenderDatabaseEnvironmentPostProcessor implements EnvironmentPostProcessor {

    private static final String SOURCE_NAME = "renderDatabaseUrl";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        boolean onRender = isRender(environment);
        if (resolveCandidates(environment, onRender).isEmpty()) {
            warnIfPostgresProfileWithoutDatabase(environment);
            failIfRenderWithoutDatabase(environment, onRender);
            return;
        }

        String source = null;
        ParsedDatabase parsed = null;
        for (UrlCandidate candidate : resolveCandidates(environment, onRender)) {
            parsed = parseDatabaseUrl(candidate.url().trim());
            if (parsed != null) {
                source = candidate.source();
                break;
            }
            System.err.println("[sabaa-db] " + candidate.source() + " ignorée (format invalide).");
        }
        if (parsed == null) {
            if (onRender) {
                throw new IllegalStateException(
                        "[sabaa-db] Aucune URL Postgres valide. "
                                + "DATABASE_URL : postgresql://sabaa:pass@dpg-xxx-a/sabaa_pz5i. "
                                + "Supprimez DATABASE_EXTERNAL_URL si mal formée.");
            }
            warnIfPostgresProfileWithoutDatabase(environment);
            return;
        }

        try {
            if (onRender && "DATABASE_EXTERNAL_URL".equals(source)) {
                validateRenderExternalHost(parsed.host());
            }

            Map<String, Object> map = new HashMap<>();
            map.put("spring.datasource.url", parsed.jdbcUrl());
            map.put("spring.datasource.username", parsed.username());
            map.put("spring.datasource.password", parsed.password());
            map.put("spring.datasource.driver-class-name", "org.postgresql.Driver");
            map.put("spring.jpa.hibernate.ddl-auto", "update");
            map.put("spring.jpa.properties.hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect");
            map.put("spring.h2.console.enabled", "false");
            map.put(
                    "spring.autoconfigure.exclude",
                    "org.springframework.boot.autoconfigure.h2.H2ConsoleAutoConfiguration");
            if (onRender) {
                map.put("spring.datasource.hikari.connection-timeout", "120000");
                map.put("spring.datasource.hikari.validation-timeout", "5000");
            }
            environment.getPropertySources().addFirst(new MapPropertySource(SOURCE_NAME, map));
            System.err.println("[sabaa-db] Postgres configuré via " + source + " (hôte: " + parsed.host() + ", base: " + parsed.database() + ").");
            System.err.println("[sabaa-db] JDBC: " + redactJdbcUrl(parsed.jdbcUrl()) + " (user=" + parsed.username() + ")");
            warnIfRenderInternalHostOnly(parsed.host());
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            if (onRender) {
                throw new IllegalStateException("[sabaa-db] Échec configuration Postgres (" + source + "): " + ex.getMessage(), ex);
            }
            System.err.println("[sabaa-db] Échec configuration Postgres (" + source + "): " + ex.getMessage());
        }
    }

    private static java.util.List<UrlCandidate> resolveCandidates(ConfigurableEnvironment environment, boolean onRender) {
        java.util.List<UrlCandidate> list = new java.util.ArrayList<>();
        String external = blankToNull(environment.getProperty("DATABASE_EXTERNAL_URL"));
        String internal = blankToNull(environment.getProperty("DATABASE_URL"));
        String spring = blankToNull(environment.getProperty("SPRING_DATASOURCE_URL"));
        if (onRender) {
            if (external != null) {
                list.add(new UrlCandidate("DATABASE_EXTERNAL_URL", external));
            }
            if (internal != null) {
                list.add(new UrlCandidate("DATABASE_URL", internal));
            }
            return list;
        }
        if (external != null) {
            list.add(new UrlCandidate("DATABASE_EXTERNAL_URL", external));
        }
        if (internal != null) {
            list.add(new UrlCandidate("DATABASE_URL", internal));
        }
        if (spring != null) {
            list.add(new UrlCandidate("SPRING_DATASOURCE_URL", spring));
        }
        return list;
    }

    private record UrlCandidate(String source, String url) {
    }

    private static boolean isRender(ConfigurableEnvironment environment) {
        return "true".equalsIgnoreCase(environment.getProperty("RENDER"));
    }

    private static String redactJdbcUrl(String jdbcUrl) {
        if (jdbcUrl == null) {
            return "";
        }
        return jdbcUrl.replaceAll("://([^:@/]+):([^@/]+)@", "://$1:***@");
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static void validateRenderExternalHost(String host) {
        if (host == null || host.isBlank()) {
            throw new IllegalStateException("[sabaa-db] DATABASE_EXTERNAL_URL : hôte Postgres manquant.");
        }
        if (host.matches("dpg-[a-z0-9]+-a")) {
            throw new IllegalStateException(
                    "[sabaa-db] DATABASE_EXTERNAL_URL utilise l'hôte interne « " + host + " ». "
                            + "Utilisez l'URL External du dashboard (…oregon-postgres.render.com:5432/…). "
                            + "Supprimez DATABASE_URL.");
        }
        if (!host.contains(".render.com")) {
            throw new IllegalStateException(
                    "[sabaa-db] DATABASE_EXTERNAL_URL : hôte « " + host + " » invalide. "
                            + "Attendu : dpg-….oregon-postgres.render.com");
        }
    }

    private static void warnIfRenderInternalHostOnly(String host) {
        if (host != null && host.matches("dpg-[a-z0-9]+-a")) {
            System.err.println(
                    "[sabaa-db] Hôte interne Render détecté. En cas de UnknownHostException, l'API et Postgres "
                            + "doivent être dans la même région Render, ou utilisez DATABASE_EXTERNAL_URL "
                            + "(onglet External du dashboard Postgres).");
        }
    }

    private static void warnIfPostgresProfileWithoutDatabase(ConfigurableEnvironment environment) {
        if (!environment.acceptsProfiles("postgres")) {
            return;
        }
        System.err.println(
                "[sabaa-db] Profil postgres actif sans DATABASE_URL : tentative jdbc:postgresql://"
                        + environment.getProperty("POSTGRES_HOST", "localhost")
                        + ":"
                        + environment.getProperty("POSTGRES_PORT", "5432")
                        + "/"
                        + environment.getProperty("POSTGRES_DB", "sabaa")
                        + " — lancez Docker (docker compose up -d) ou liez Postgres sur Render.");
    }

    private static void failIfRenderWithoutDatabase(ConfigurableEnvironment environment, boolean onRender) {
        if (!onRender) {
            return;
        }
        throw new IllegalStateException(
                "Render : DATABASE_EXTERNAL_URL ou DATABASE_URL est obligatoire. "
                        + "External : postgresql://…@dpg-….oregon-postgres.render.com:5432/sabaa_pz5i. "
                        + "Ou liez sabaa-db au service API (URL interne, même région oregon).");
    }

    private static ParsedDatabase parseDatabaseUrl(String trimmed) {
        if (trimmed.startsWith("jdbc:postgresql://") || trimmed.startsWith("jdbc:postgres://")) {
            return parseJdbcUrl(trimmed);
        }
        if (trimmed.startsWith("postgresql://") || trimmed.startsWith("postgres://")) {
            return parsePostgresSchemeUrl(trimmed);
        }
        return null;
    }

    private static ParsedDatabase parseJdbcUrl(String jdbcUrl) {
        String withoutPrefix = jdbcUrl.startsWith("jdbc:postgresql://")
                ? jdbcUrl.substring("jdbc:postgresql://".length())
                : jdbcUrl.substring("jdbc:postgres://".length());

        int slash = withoutPrefix.indexOf('/');
        if (slash < 0) {
            return null;
        }
        String hostPort = withoutPrefix.substring(0, slash);
        String databasePart = withoutPrefix.substring(slash + 1);

        int port = 5432;
        String host = hostPort.trim();
        int portColon = hostPort.lastIndexOf(':');
        if (portColon > 0) {
            host = hostPort.substring(0, portColon).trim();
            port = Integer.parseInt(hostPort.substring(portColon + 1).trim());
        }

        return new ParsedDatabase(host, port, databaseNameFromPart(databasePart), "", "", withSslMode(jdbcUrl));
    }

    private static ParsedDatabase parsePostgresSchemeUrl(String trimmed) {
        String withoutScheme = trimmed.startsWith("postgresql://")
                ? trimmed.substring("postgresql://".length())
                : trimmed.substring("postgres://".length());

        int at = withoutScheme.lastIndexOf('@');
        if (at < 0) {
            return null;
        }
        String userInfo = withoutScheme.substring(0, at);
        String hostAndDb = withoutScheme.substring(at + 1);

        int userColon = userInfo.indexOf(':');
        String username = userColon >= 0
                ? urlDecode(userInfo.substring(0, userColon))
                : urlDecode(userInfo);
        String password = userColon >= 0 ? urlDecode(userInfo.substring(userColon + 1)) : "";

        int slash = hostAndDb.indexOf('/');
        if (slash < 0) {
            return null;
        }
        String hostPort = hostAndDb.substring(0, slash);
        String databasePart = hostAndDb.substring(slash + 1);
        int queryStart = databasePart.indexOf('?');
        String database = queryStart >= 0 ? databasePart.substring(0, queryStart) : databasePart;
        String query = queryStart >= 0 ? databasePart.substring(queryStart + 1) : "";
        if (database.isEmpty()) {
            return null;
        }

        int port = 5432;
        String host = hostPort.trim();
        int portColon = hostPort.lastIndexOf(':');
        if (portColon > 0) {
            host = hostPort.substring(0, portColon).trim();
            port = Integer.parseInt(hostPort.substring(portColon + 1).trim());
        }

        String jdbcUrl = "jdbc:postgresql://" + host + ":" + port + "/" + database;
        jdbcUrl = withSslMode(jdbcUrl, query);
        return new ParsedDatabase(host, port, database, username, password, jdbcUrl);
    }

    private static String databaseNameFromPart(String databasePart) {
        int queryStart = databasePart.indexOf('?');
        String name = queryStart >= 0 ? databasePart.substring(0, queryStart) : databasePart;
        return name.isBlank() ? "?" : name;
    }

    private static String withSslMode(String jdbcUrl) {
        return withSslMode(jdbcUrl, jdbcUrl.contains("?") ? jdbcUrl.substring(jdbcUrl.indexOf('?') + 1) : "");
    }

    private static String withSslMode(String jdbcUrl, String query) {
        String base = jdbcUrl.contains("?") ? jdbcUrl.substring(0, jdbcUrl.indexOf('?')) : jdbcUrl;
        String merged = query;
        if (merged == null || merged.isBlank()) {
            merged = "sslmode=require&connectTimeout=90&socketTimeout=90";
        } else {
            if (!merged.contains("sslmode=")) {
                merged += "&sslmode=require";
            }
            if (!merged.contains("connectTimeout=")) {
                merged += "&connectTimeout=90";
            }
            if (!merged.contains("socketTimeout=")) {
                merged += "&socketTimeout=90";
            }
        }
        return base + "?" + merged;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private static String urlDecode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private record ParsedDatabase(String host, int port, String database, String username, String password, String jdbcUrl) {
    }
}
