package com.sabaa.quiz.config;

import com.sabaa.quiz.tassbi7.Tassbi7Properties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class CorsConfig implements WebMvcConfigurer {

    private final Tassbi7Properties tassbi7;

    public CorsConfig(Tassbi7Properties tassbi7) {
        this.tassbi7 = tassbi7;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // TASSBI7 : cookie de session => origines explicites + credentials (jamais de joker). Doit précéder /api/**.
        registry.addMapping("/api/tassbi7/**")
                .allowedOrigins(tassbi7.getAllowedOrigins().toArray(String[]::new))
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("Content-Type", "X-Tassbi7-Client")
                .allowCredentials(true)
                .maxAge(3600);
        registry.addMapping("/api/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*");
    }
}
