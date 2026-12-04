package com.sabaa.quiz.tassbi7.security;

import com.sabaa.quiz.tassbi7.Tassbi7Properties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

import java.time.Duration;

/**
 * Chaîne Spring Security DÉDIÉE à {@code /api/tassbi7/**}, prioritaire sur la chaîne existante.
 * La chaîne principale (Yomna, quiz, académies, dashboard) n'est pas modifiée.
 * <p>
 * Ici, rien n'est ouvert globalement : seule la création de session anonyme est publique ;
 * tout le reste exige un cookie de session signé valide.
 */
@Configuration
public class Tassbi7SecurityConfig {

    @Bean
    @Order(-1)
    public SecurityFilterChain tassbi7SecurityFilterChain(
            HttpSecurity http,
            Tassbi7SessionService sessions,
            Tassbi7RateLimiter limiter,
            Tassbi7Properties props
    ) throws Exception {
        http.securityMatcher("/api/tassbi7/**");
        // CSRF « jeton » remplacé par la vérification Origin + en-tête personnalisé dans Tassbi7AccessFilter
        // (le front et l'API peuvent être sur des domaines différents : un cookie CSRF ne serait pas lisible).
        http.csrf(csrf -> csrf.disable());
        http.cors(Customizer.withDefaults());
        http.sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        http.requestCache(rc -> rc.disable());
        http.addFilterBefore(new Tassbi7AccessFilter(sessions, limiter, props), UsernamePasswordAuthenticationFilter.class);

        http.authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.OPTIONS, "/api/tassbi7/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/tassbi7/session").permitAll()
                .anyRequest().hasAuthority(Tassbi7AccessFilter.AUTHORITY)
        );

        http.exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, e) -> writeError(res, 401, "SESSION_REQUIRED"))
                .accessDeniedHandler((req, res, e) -> writeError(res, 403, "FORBIDDEN"))
        );

        http.headers(h -> h
                .frameOptions(HeadersConfigurer.FrameOptionsConfig::deny)
                .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'none'; frame-ancestors 'none'"))
                .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                .httpStrictTransportSecurity(hsts -> hsts
                        .includeSubDomains(true)
                        .maxAgeInSeconds(Duration.ofDays(365).toSeconds()))
                .permissionsPolicy(p -> p.policy("microphone=(self), camera=(), geolocation=()"))
        );
        return http.build();
    }

    private static void writeError(jakarta.servlet.http.HttpServletResponse res, int status, String code) throws java.io.IOException {
        res.setStatus(status);
        res.setContentType("application/json");
        res.setCharacterEncoding("UTF-8");
        res.getWriter().write("{\"code\":\"" + code + "\"}");
    }
}
