package com.sabaa.quiz.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.www.BasicAuthenticationEntryPoint;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Pour les routes {@code /api/**} : 401 JSON sans en-tête {@code WWW-Authenticate: Basic}.
 * Sinon le navigateur affiche sa propre fenêtre « Se connecter » en plus du formulaire React (axios),
 * ce qui fait échouer la connexion ou crée une double saisie.
 * <p>
 * Pour {@code /db/**} et autres pages HTML : comportement Basic classique (boîte du navigateur utile).
 */
public class SabaaAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final BasicAuthenticationEntryPoint browserBasic = new BasicAuthenticationEntryPoint();

    public SabaaAuthenticationEntryPoint() {
        browserBasic.setRealmName("Sabaa Admin");
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException
    ) throws IOException {
        String uri = request.getRequestURI();
        if (uri != null && uri.startsWith("/api")) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write("{\"error\":\"Unauthorized\"}");
            return;
        }
        browserBasic.commence(request, response, authException);
    }
}
