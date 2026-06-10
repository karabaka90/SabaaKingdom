package com.sabaa.quiz.controller;

import com.sabaa.quiz.persistence.entity.GeneratedQuestionEntity;
import com.sabaa.quiz.persistence.entity.QuestionReportEntity;
import com.sabaa.quiz.persistence.entity.QuestionUsageEntity;
import com.sabaa.quiz.persistence.repository.GeneratedQuestionRepository;
import com.sabaa.quiz.persistence.repository.QuestionReportRepository;
import com.sabaa.quiz.persistence.repository.QuestionUsageRepository;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.util.HtmlUtils;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

/**
 * Consultation simple des tables JPA dans le navigateur (dev). Désactiver en prod :
 * {@code app.db-browser.enabled=false}.
 */
@Controller
@RequestMapping("/db")
@ConditionalOnProperty(prefix = "app.db-browser", name = "enabled", havingValue = "true", matchIfMissing = true)
public class DbBrowserController {

    private static final int PAGE_SIZE = 80;

    private final GeneratedQuestionRepository generatedQuestionRepository;
    private final QuestionUsageRepository questionUsageRepository;
    private final QuestionReportRepository questionReportRepository;
    private final boolean h2ConsoleEnabled;
    private final DataSource dataSource;

    public DbBrowserController(
            GeneratedQuestionRepository generatedQuestionRepository,
            QuestionUsageRepository questionUsageRepository,
            QuestionReportRepository questionReportRepository,
            DataSource dataSource,
            @Value("${spring.h2.console.enabled:false}") boolean h2ConsoleEnabled
    ) {
        this.generatedQuestionRepository = generatedQuestionRepository;
        this.questionUsageRepository = questionUsageRepository;
        this.questionReportRepository = questionReportRepository;
        this.dataSource = dataSource;
        this.h2ConsoleEnabled = h2ConsoleEnabled;
    }

    @GetMapping(value = {"", "/"}, produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public String index() {
        String h2 = h2ConsoleEnabled
                ? "<p><a href=\"/h2-console\">Console H2 (SQL libre)</a></p>"
                : "<p><em>Console H2 désactivée (profil PostgreSQL ou config).</em></p>";
        return wrapPage(
                "Base de données — Sabaa",
                "<h1>Base de données</h1>"
                        + connectionInfoHtml()
                        + "<p>Données issues des entités JPA (PostgreSQL Render ou H2 local).</p>"
                        + "<ul>"
                        + "<li><a href=\"/db/questions\">Questions générées</a> (<code>generated_questions</code>)</li>"
                        + "<li><a href=\"/db/question-reports\">Signalements</a> (<code>question_reports</code>)</li>"
                        + "<li><a href=\"/db/usage\">Historique d’usage</a> (<code>question_usage</code>)</li>"
                        + "</ul>"
                        + h2
        );
    }

    private String connectionInfoHtml() {
        if (!(dataSource instanceof HikariDataSource hikari)) {
            return "<p><strong>Connexion :</strong> source inconnue.</p>";
        }
        String jdbcUrl = hikari.getJdbcUrl();
        boolean postgres = jdbcUrl.startsWith("jdbc:postgresql:");
        boolean h2 = jdbcUrl.startsWith("jdbc:h2:");
        StringBuilder html = new StringBuilder();
        html.append("<div style=\"background:#f6f0e6;border:1px solid #d4aa5a;border-radius:8px;padding:12px;margin:12px 0\">");
        html.append("<p><strong>Connexion active</strong></p><ul>");
        html.append("<li><strong>JDBC :</strong> <code>").append(esc(jdbcUrl)).append("</code></li>");
        html.append("<li><strong>Utilisateur :</strong> <code>").append(esc(hikari.getUsername())).append("</code></li>");
        if (h2) {
            html.append("<li style=\"color:#a33\"><strong>⚠ H2</strong> — les tables ne sont pas dans Postgres Render. ")
                    .append("Sur Render, gardez <code>DATABASE_URL</code> et supprimez <code>DATABASE_EXTERNAL_URL</code> mal formée.</li>");
        }
        if (postgres) {
            try (Connection connection = dataSource.getConnection()) {
                String catalog = connection.getCatalog();
                List<String> tables = listPublicTables(connection);
                html.append("<li><strong>Base Postgres :</strong> <code>").append(esc(catalog)).append("</code></li>");
                html.append("<li><strong>Tables (public) :</strong> ");
                if (tables.isEmpty()) {
                    html.append("<em>aucune — redémarrez l’API une fois connectée à Postgres</em>");
                } else {
                    html.append("<code>").append(esc(String.join(", ", tables))).append("</code>");
                }
                html.append("</li>");
            } catch (Exception ex) {
                html.append("<li style=\"color:#a33\">Impossible de lire les tables : ")
                        .append(esc(ex.getMessage())).append("</li>");
            }
        }
        html.append("</ul></div>");
        return html.toString();
    }

    private static List<String> listPublicTables(Connection connection) throws Exception {
        List<String> tables = new ArrayList<>();
        DatabaseMetaData meta = connection.getMetaData();
        String catalog = connection.getCatalog();
        try (ResultSet rs = meta.getTables(catalog, "public", "%", new String[] {"TABLE"})) {
            while (rs.next()) {
                tables.add(rs.getString("TABLE_NAME"));
            }
        }
        return tables;
    }

    @GetMapping(value = "/questions", produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public String questions(@RequestParam(defaultValue = "0") int page) {
        Page<GeneratedQuestionEntity> pg = generatedQuestionRepository.findAll(
                PageRequest.of(Math.max(0, page), PAGE_SIZE, Sort.by(Sort.Direction.DESC, "createdAt")));
        StringBuilder rows = new StringBuilder();
        for (GeneratedQuestionEntity e : pg.getContent()) {
            rows.append("<tr><td>")
                    .append(e.getId())
                    .append("</td><td>")
                    .append(esc(e.getBucket()))
                    .append("</td><td>")
                    .append(esc(e.getSignature()))
                    .append("</td><td>")
                    .append(esc(e.getQuestionText()))
                    .append("</td><td>")
                    .append(esc(e.getChoicesJson()))
                    .append("</td><td>")
                    .append(e.getCorrectIndex())
                    .append("</td><td>")
                    .append(esc(e.getSource()))
                    .append("</td><td>")
                    .append(esc(String.valueOf(e.getCreatedAt())))
                    .append("</td><td>")
                    .append(e.isReported())
                    .append("</td></tr>\n");
        }
        String nav = pagerNav("/db/questions", pg);
        return wrapPage(
                "Questions générées",
                "<h1>generated_questions</h1>"
                        + "<p><a href=\"/db\">← Accueil</a></p>"
                        + nav
                        + "<table border=\"1\" cellpadding=\"6\" cellspacing=\"0\">"
                        + "<thead><tr><th>id</th><th>bucket</th><th>signature</th><th>question</th>"
                        + "<th>choices_json</th><th>correct</th><th>source</th><th>created</th><th>reported</th></tr></thead>"
                        + "<tbody>" + rows + "</tbody></table>"
                        + nav
        );
    }

    @GetMapping(value = "/question-reports", produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public String questionReports(@RequestParam(defaultValue = "0") int page) {
        Page<QuestionReportEntity> pg = questionReportRepository.findAll(
                PageRequest.of(Math.max(0, page), PAGE_SIZE, Sort.by(Sort.Direction.DESC, "createdAt")));
        StringBuilder rows = new StringBuilder();
        for (QuestionReportEntity e : pg.getContent()) {
            rows.append("<tr><td>")
                    .append(e.getId())
                    .append("</td><td>")
                    .append(e.getQuestion().getId())
                    .append("</td><td>")
                    .append(esc(e.getReporterEmail()))
                    .append("</td><td>")
                    .append(esc(String.valueOf(e.getCreatedAt())))
                    .append("</td><td>")
                    .append(esc(e.getReportText()))
                    .append("</td><td>")
                    .append(e.isReadByAdmin())
                    .append("</td></tr>\n");
        }
        String nav = pagerNav("/db/question-reports", pg);
        return wrapPage(
                "Signalements question_reports",
                "<h1>question_reports</h1>"
                        + "<p><a href=\"/db\">← Accueil</a></p>"
                        + nav
                        + "<table border=\"1\" cellpadding=\"6\" cellspacing=\"0\">"
                        + "<thead><tr><th>id</th><th>question_id</th><th>email</th><th>created_at</th><th>report_text</th><th>read_by_admin</th></tr></thead>"
                        + "<tbody>" + rows + "</tbody></table>"
                        + nav
        );
    }

    @GetMapping(value = "/usage", produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public String usage(@RequestParam(defaultValue = "0") int page) {
        Page<QuestionUsageEntity> pg = questionUsageRepository.findAll(
                PageRequest.of(Math.max(0, page), PAGE_SIZE, Sort.by(Sort.Direction.DESC, "usedAt")));
        StringBuilder rows = new StringBuilder();
        for (QuestionUsageEntity e : pg.getContent()) {
            rows.append("<tr><td>")
                    .append(e.getId())
                    .append("</td><td>")
                    .append(esc(e.getBucket()))
                    .append("</td><td>")
                    .append(esc(e.getFingerprint()))
                    .append("</td><td>")
                    .append(esc(String.valueOf(e.getUsedAt())))
                    .append("</td></tr>\n");
        }
        String nav = pagerNav("/db/usage", pg);
        return wrapPage(
                "Historique question_usage",
                "<h1>question_usage</h1>"
                        + "<p><a href=\"/db\">← Accueil</a></p>"
                        + nav
                        + "<table border=\"1\" cellpadding=\"6\" cellspacing=\"0\">"
                        + "<thead><tr><th>id</th><th>bucket</th><th>fingerprint</th><th>used_at</th></tr></thead>"
                        + "<tbody>" + rows + "</tbody></table>"
                        + nav
        );
    }

    private static String esc(String s) {
        return HtmlUtils.htmlEscape(s == null ? "" : s);
    }

    private static String wrapPage(String title, String body) {
        return "<!DOCTYPE html><html lang=\"fr\"><head><meta charset=\"UTF-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<title>" + esc(title) + "</title>"
                + "<style>body{font-family:system-ui,sans-serif;margin:1rem;line-height:1.4}"
                + "table{font-size:13px;border-collapse:collapse;max-width:100%}"
                + "td{vertical-align:top;word-break:break-word}</style></head><body>"
                + body
                + "</body></html>";
    }

    private static String pagerNav(String basePath, Page<?> pg) {
        int p = pg.getNumber();
        int total = pg.getTotalPages();
        if (total <= 1) {
            return "<p>Total : " + pg.getTotalElements() + " ligne(s).</p>";
        }
        StringBuilder b = new StringBuilder();
        b.append("<p>Page ").append(p + 1).append(" / ").append(total)
                .append(" — ").append(pg.getTotalElements()).append(" ligne(s). ");
        if (pg.hasPrevious()) {
            b.append("<a href=\"").append(basePath).append("?page=").append(p - 1).append("\">← Précédent</a> ");
        }
        if (pg.hasNext()) {
            b.append("<a href=\"").append(basePath).append("?page=").append(p + 1).append("\">Suivant →</a>");
        }
        b.append("</p>");
        return b.toString();
    }
}
