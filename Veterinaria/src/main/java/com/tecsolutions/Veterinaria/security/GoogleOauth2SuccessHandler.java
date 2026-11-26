package com.tecsolutions.Veterinaria.security;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.tecsolutions.Veterinaria.services.AuthService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class GoogleOauth2SuccessHandler implements AuthenticationSuccessHandler {

    private static final Logger log = LoggerFactory.getLogger(GoogleOauth2SuccessHandler.class);

    private final AuthService authService;
    private final String frontendUrl;

    public GoogleOauth2SuccessHandler(
            @Lazy AuthService authService,
            @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.authService = authService;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication) throws IOException {
        OAuth2User googleUser = (OAuth2User) authentication.getPrincipal();
        String email = googleUser.getAttribute("email");
        Object emailVerified = googleUser.getAttribute("email_verified");

        if (email == null || email.isBlank() || !Boolean.TRUE.equals(emailVerified)) {
            GoogleOauth2FailureHandler.redirectWithError(response, frontendUrl, "Correo de Google no verificado");
            return;
        }

        try {
            String token = authService.loginWithGoogle(email);
            response.sendRedirect(frontendUrl + "/oauth2/callback#token=" + token);
        } catch (ResponseStatusException ex) {
            String message = ex.getReason() != null ? ex.getReason() : "Error al iniciar sesión con Google";
            GoogleOauth2FailureHandler.redirectWithError(response, frontendUrl, message);
        } catch (RuntimeException ex) {
            log.error("Error inesperado al completar inicio de sesión con Google", ex);
            GoogleOauth2FailureHandler.redirectWithError(response, frontendUrl, "Error al iniciar sesión con Google");
        }
    }
}
