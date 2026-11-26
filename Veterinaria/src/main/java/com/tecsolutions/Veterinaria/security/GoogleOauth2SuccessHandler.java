package com.tecsolutions.Veterinaria.security;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import com.tecsolutions.Veterinaria.repository.UsuarioRepository;
import com.tecsolutions.Veterinaria.services.AuditoriaService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class GoogleOauth2SuccessHandler implements AuthenticationSuccessHandler {

    private final UsuarioRepository usuarioRepository;
    private final JwtUtil jwtUtil;
    private final AuditoriaService auditoriaService;
    private final String frontendUrl;

    public GoogleOauth2SuccessHandler(
            UsuarioRepository usuarioRepository,
            JwtUtil jwtUtil,
            AuditoriaService auditoriaService,
            @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.usuarioRepository = usuarioRepository;
        this.jwtUtil = jwtUtil;
        this.auditoriaService = auditoriaService;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication) throws IOException {
        OAuth2User googleUser = (OAuth2User) authentication.getPrincipal();
        String email = googleUser.getAttribute("email");
        Object emailVerified = googleUser.getAttribute("email_verified");

        if (email == null || email.isBlank() || !Boolean.TRUE.equals(emailVerified)) {
            redirectWithError(response, "Correo de Google no verificado");
            return;
        }

        var usuarioOptional = usuarioRepository.findByEmailIgnoreCase(email);
        if (usuarioOptional.isEmpty()) {
            redirectWithError(response, "Usuario no encontrado. Solicita al administrador que registre tu correo");
            return;
        }

        var usuario = usuarioOptional.get();
        if (!Boolean.TRUE.equals(usuario.getIsActive())) {
            redirectWithError(response, "Usuario inactivo");
            return;
        }

        String token = jwtUtil.generateToken(usuario.getUsername(), usuario.getRol().getValue());
        try {
            auditoriaService.registrarAccion(usuario, "LOGIN", "/login/oauth2/code/google", null,
                    "Inicio de sesión con Google exitoso");
        } catch (Exception ignored) {
        }

        response.sendRedirect(frontendUrl + "/oauth2/callback#token=" + token);
    }

    private void redirectWithError(HttpServletResponse response, String message) throws IOException {
        String encoded = URLEncoder.encode(message, StandardCharsets.UTF_8);
        response.sendRedirect(frontendUrl + "/login?oauth_error=" + encoded);
    }
}
