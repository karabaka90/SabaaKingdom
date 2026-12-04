package com.sabaa.quiz.config;

import com.sabaa.quiz.auth.security.JwtAuthenticationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public AuthenticationEntryPoint sabaaAuthenticationEntryPoint() {
        return new SabaaAuthenticationEntryPoint();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    @Order(0)
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            AuthenticationEntryPoint sabaaAuthenticationEntryPoint,
            JwtAuthenticationFilter jwtAuthenticationFilter
    ) throws Exception {
        http.csrf(csrf -> csrf.disable());
        http.cors(Customizer.withDefaults());
        http.sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        http.exceptionHandling(ex -> ex.authenticationEntryPoint(sabaaAuthenticationEntryPoint));
        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        http.authorizeHttpRequests(auth -> auth
                // Préflight CORS (navigateur) sans en-tête Authorization — obligatoire si le front appelle l’API en cross-origin
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers("/error").permitAll()
                .requestMatchers("/ws/**").permitAll()
                .requestMatchers("/h2-console/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/billing/webhook").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/dashboard/claims").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/register").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/verify").permitAll()
                .requestMatchers("/api/auth/**").authenticated()
                // PathPattern : inclure explicitement la racine /api/dashboard (pas seulement les sous-chemins)
                .requestMatchers("/api/dashboard", "/api/dashboard/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/academy/demo-info").permitAll()
                .requestMatchers("/api/academy/**").authenticated()
                .requestMatchers("/db/**").authenticated()
                .anyRequest().permitAll()
        );
        http.httpBasic(basic -> basic.authenticationEntryPoint(sabaaAuthenticationEntryPoint));
        http.headers(h -> h.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin));
        return http.build();
    }

    @Bean
    public UserDetailsService dashboardUserDetailsService(DashboardAuthProperties dashboardAuth) {
        var user = User.builder()
                .username(dashboardAuth.getUsername())
                .password("{noop}" + dashboardAuth.getPassword())
                .roles("ADMIN")
                .build();
        return new InMemoryUserDetailsManager(user);
    }
}
