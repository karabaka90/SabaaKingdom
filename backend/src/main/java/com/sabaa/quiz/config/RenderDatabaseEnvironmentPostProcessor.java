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
        String databaseUrl = resolveDatabaseUrl(environment, onRender);
        if (databaseUrl == null) {
            warnIfPostgresProfileWithoutDatabase(environment);
            failIfRenderWithoutDatabase(environment, onRender);
            return;
        }

        String source = resolveSource(environment, databaseUrl, onRender);

        String trimmed = databaseUrl.trim();
        try {
            ParsedDatabase parsed = parseDatabaseUrl(trimmed);
            if (parsed == null) {
                String message = source + " présente mais non reconnue (attendu postgres:// ou jdbc:postgresql://).";
                if (onRender) {
                    throw new IllegalStateException("[sabaa-db] " + message);
                }
                System.err.println("[sabaa-db] " + message + " Vérifiez la liaison Postgres sur Render.");
                return;
            }

            Map<String, Object> map = new HashMap<>();
            map.put("spring.datasource.url", parsed.jdbcUrl());
            map.put("spring.datasource.username", parsed.username());
            map.put("spring.datasource.password", parsed.password());
            map.put("spring.jpa.properties.hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect");
            map.put("spring.h2.console.enabled", "false");
            if (onRender) {
                if ("DATABASE_EXTERNAL_URL".equals(source)) {
                    validateRenderExternalHost(parsed.host());
                }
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
                throw new IllegalStateException("[sabaa-db] Échec parsing " + source + ": " + ex.getMessage(), ex);
            }
            System.err.println("[sabaa-db] Échec parsing " + source + ": " + ex.getMessage());
        }
    }

    private static boolean isRender(ConfigurableEnvironment environment) {
        return "true".equalsIgnoreCase(environment.getProperty("RENDER"));
    }

    /**
     * Sur Render : {@code DATABASE_EXTERNAL_URL} en priorité (DBeaver / URL publique),
     * sinon {@code DATABASE_URL} interne (réseau privé, même région).
     */
    private static String resolveDatabaseUrl(ConfigurableEnvironment environment, boolean onRender) {
        String external = blankToNull(environment.getProperty("DATABASE_EXTERNAL_URL"));
        String internal = blankToNull(environment.getProperty("DATABASE_URL"));
        if (onRender) {
            return firstNonBlank(external, internal);
        }
        return firstNonBlank(
                external,
                internal,
                blankToNull(environment.getProperty("SPRING_DATASOURCE_URL")));
    }

    private static String resolveSource(ConfigurableEnvironment environment, String databaseUrl, boolean onRender) {
        String external = blankToNull(environment.getProperty("DATABASE_EXTERNAL_URL"));
        String internal = blankToNull(environment.getProperty("DATABASE_URL"));
        if (databaseUrl.equals(external)) {
            return "DATABASE_EXTERNAL_URL";
        }
        if (databaseUrl.equals(internal)) {
            return "DATABASE_URL";
        }
        return "SPRING_DATASOURCE_URL";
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
