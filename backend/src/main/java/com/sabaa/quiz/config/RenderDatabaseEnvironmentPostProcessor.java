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
 * Converts Render-style {@code DATABASE_URL} ({@code postgresql://user:pass@host:port/db}) into
 * {@code spring.datasource.*} so Hikari receives a valid JDBC URL. Render injects this when a
 * Postgres instance is linked; it avoids mis-setting {@code POSTGRES_HOST} to a full URL.
 */
public class RenderDatabaseEnvironmentPostProcessor implements EnvironmentPostProcessor {

    private static final String SOURCE_NAME = "renderDatabaseUrl";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String databaseUrl = environment.getProperty("DATABASE_URL");
        if (databaseUrl == null || databaseUrl.isBlank()) {
            return;
        }
        String trimmed = databaseUrl.trim();
        if (!trimmed.startsWith("postgresql://")) {
            return;
        }

        try {
            String withoutScheme = trimmed.substring("postgresql://".length());
            int at = withoutScheme.lastIndexOf('@');
            if (at < 0) {
                return;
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
                return;
            }
            String hostPort = hostAndDb.substring(0, slash);
            String database = hostAndDb.substring(slash + 1);
            if (database.isEmpty()) {
                return;
            }

            int port = 5432;
            String host = hostPort;
            int portColon = hostPort.lastIndexOf(':');
            if (portColon > 0) {
                host = hostPort.substring(0, portColon);
                port = Integer.parseInt(hostPort.substring(portColon + 1));
            }

            String jdbcUrl = "jdbc:postgresql://" + host + ":" + port + "/" + database;
            Map<String, Object> map = new HashMap<>();
            map.put("spring.datasource.url", jdbcUrl);
            map.put("spring.datasource.username", username);
            map.put("spring.datasource.password", password);
            environment.getPropertySources().addFirst(new MapPropertySource(SOURCE_NAME, map));
        } catch (NumberFormatException ignored) {
            // leave defaults; startup will fail with a clear datasource error if misconfigured
        }
    }

    private static String urlDecode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
}
