package com.tecsolutions.Veterinaria.security;

import java.io.IOException;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tecsolutions.Veterinaria.dto.TokenDTO;
import com.tecsolutions.Veterinaria.repository.UsuarioRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class GoogleOauth2SuccessHandler implements AuthenticationSuccessHandler {

    private final UsuarioRepository usuarioRepository;
    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication) throws IOException {
        OAuth2User googleUser = (OAuth2User) authentication.getPrincipal();
        String email = googleUser.getAttribute("email");
        Object emailVerified = googleUser.getAttribute("email_verified");

        if (email == null || !Boolean.TRUE.equals(emailVerified)) {
            writeJson(response, HttpServletResponse.SC_UNAUTHORIZED,
                    Map.of("detail", "Correo de Google no verificado"));
            return;
        }

        var usuarioOptional = usuarioRepository.findByEmailIgnoreCase(email);
        if (usuarioOptional.isEmpty()) {
            writeJson(response, HttpServletResponse.SC_FORBIDDEN,
                    Map.of("detail", "Usuario no encontrado. Solicita al administrador que registre tu correo"));
            return;
        }

        var usuario = usuarioOptional.get();
        if (!Boolean.TRUE.equals(usuario.getIsActive())) {
            writeJson(response, HttpServletResponse.SC_FORBIDDEN,
                    Map.of("detail", "Usuario inactivo"));
            return;
        }

        String token = jwtUtil.generateToken(usuario.getUsername(), usuario.getRol().getValue());
        writeJson(response, HttpServletResponse.SC_OK, TokenDTO.builder().accessToken(token).build());
    }

    private void writeJson(HttpServletResponse response, int status, Object body) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), body);
    }

}
