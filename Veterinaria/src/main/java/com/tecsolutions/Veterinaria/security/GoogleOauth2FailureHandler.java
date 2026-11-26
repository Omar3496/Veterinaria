package com.tecsolutions.Veterinaria.security;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class GoogleOauth2FailureHandler implements AuthenticationFailureHandler {

    private static final Logger log = LoggerFactory.getLogger(GoogleOauth2FailureHandler.class);

    private final HttpCookieOAuth2AuthorizationRequestRepository authorizationRequestRepository;
    private final String frontendUrl;

    public GoogleOauth2FailureHandler(
            HttpCookieOAuth2AuthorizationRequestRepository authorizationRequestRepository,
            @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.authorizationRequestRepository = authorizationRequestRepository;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
            AuthenticationException exception) throws IOException {
        log.warn("Google OAuth2 login failed: {}", exception.getMessage());
        authorizationRequestRepository.deleteCookie(request, response);

        String message = "Error al iniciar sesión con Google";
        if (exception instanceof OAuth2AuthenticationException oauthEx
                && "access_denied".equalsIgnoreCase(oauthEx.getError().getErrorCode())) {
            message = "Inicio de sesión con Google cancelado";
        }

        redirectWithError(response, frontendUrl, message);
    }

    static void redirectWithError(HttpServletResponse response, String frontendUrl, String message) throws IOException {
        String encoded = URLEncoder.encode(message, StandardCharsets.UTF_8);
        response.sendRedirect(frontendUrl + "/login?oauth_error=" + encoded);
    }
}
