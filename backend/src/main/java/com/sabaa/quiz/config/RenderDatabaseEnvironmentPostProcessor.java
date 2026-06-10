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
        String databaseUrl = firstNonBlank(
                environment.getProperty("DATABASE_EXTERNAL_URL"),
                environment.getProperty("DATABASE_URL"),
                environment.getProperty("SPRING_DATASOURCE_URL"));
        if (databaseUrl == null) {
            warnIfPostgresProfileWithoutDatabase(environment);
            failIfRenderWithoutDatabase(environment);
            return;
        }

        String source = databaseUrl.equals(environment.getProperty("DATABASE_EXTERNAL_URL"))
                ? "DATABASE_EXTERNAL_URL"
                : databaseUrl.equals(environment.getProperty("DATABASE_URL"))
                        ? "DATABASE_URL"
                        : "SPRING_DATASOURCE_URL";

        String trimmed = databaseUrl.trim();
        try {
            ParsedDatabase parsed = parseDatabaseUrl(trimmed);
            if (parsed == null) {
                System.err.println(
                        "[sabaa-db] " + source + " présente mais non reconnue (attendu postgres:// ou jdbc:postgresql://). "
                                + "Vérifiez la liaison Postgres sur Render.");
                return;
            }

            Map<String, Object> map = new HashMap<>();
            map.put("spring.datasource.url", parsed.jdbcUrl());
            map.put("spring.datasource.username", parsed.username());
            map.put("spring.datasource.password", parsed.password());
            map.put("spring.jpa.properties.hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect");
            map.put("spring.h2.console.enabled", "false");
            environment.getPropertySources().addFirst(new MapPropertySource(SOURCE_NAME, map));
            System.err.println("[sabaa-db] Postgres configuré via " + source + " (hôte: " + parsed.host() + ").");
            warnIfRenderInternalHostOnly(parsed.host());
        } catch (Exception ex) {
            System.err.println("[sabaa-db] Échec parsing " + source + ": " + ex.getMessage());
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

    private static void failIfRenderWithoutDatabase(ConfigurableEnvironment environment) {
        if (!"true".equalsIgnoreCase(environment.getProperty("RENDER"))) {
            return;
        }
        throw new IllegalStateException(
                "Render : DATABASE_URL ou DATABASE_EXTERNAL_URL est obligatoire "
                        + "(postgresql://user:pass@host:5432/sabaa_pz5i). Sans cela l'API utilise H2 "
                        + "dans le conteneur et Postgres Render reste vide.");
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

        return new ParsedDatabase(host, port, databasePart, "", "", withSslMode(jdbcUrl));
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

    private static String withSslMode(String jdbcUrl) {
        return withSslMode(jdbcUrl, jdbcUrl.contains("?") ? jdbcUrl.substring(jdbcUrl.indexOf('?') + 1) : "");
    }

    private static String withSslMode(String jdbcUrl, String query) {
        String base = jdbcUrl.contains("?") ? jdbcUrl.substring(0, jdbcUrl.indexOf('?')) : jdbcUrl;
        if (query == null || query.isBlank()) {
            return base + "?sslmode=require";
        }
        if (query.contains("sslmode=")) {
            return base + "?" + query;
        }
        return base + "?" + query + "&sslmode=require";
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
