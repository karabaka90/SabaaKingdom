package com.sabaa.quiz.config;

import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
public class DatabaseStartupDiagnostics {

    private final DataSource dataSource;

    public DatabaseStartupDiagnostics(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void logDatabaseInfo() {
        if (!(dataSource instanceof HikariDataSource hikari)) {
            log.warn("[sabaa-db] Source de données inattendue : {}", dataSource.getClass().getSimpleName());
            return;
        }

        String jdbcUrl = hikari.getJdbcUrl();
        if (jdbcUrl.startsWith("jdbc:h2:")) {
            log.warn("""
                    [sabaa-db] H2 actif ({}) — les tables JPA ne sont PAS dans Postgres Render.
                    Sur Render, définissez DATABASE_EXTERNAL_URL (URL externe avec :5432) puis redéployez.""",
                    jdbcUrl);
            return;
        }

        if (!jdbcUrl.startsWith("jdbc:postgresql:")) {
            log.info("[sabaa-db] JDBC : {}", jdbcUrl);
            return;
        }

        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData meta = connection.getMetaData();
            String catalog = connection.getCatalog();
            List<String> tables = new ArrayList<>();
            try (ResultSet rs = meta.getTables(catalog, "public", "%", new String[] {"TABLE"})) {
                while (rs.next()) {
                    tables.add(rs.getString("TABLE_NAME"));
                }
            }
            log.info("[sabaa-db] Postgres connecté — base={}, tables public={}",
                    catalog, tables.isEmpty() ? "(aucune — redémarrer après ddl-auto)" : tables);
        } catch (Exception ex) {
            log.warn("[sabaa-db] Postgres ({}) — impossible de lister les tables : {}",
                    jdbcUrl, ex.getMessage());
        }
    }
}
