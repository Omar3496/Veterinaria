package com.tecsolutions.Veterinaria.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tecsolutions.Veterinaria.model.RolEnum;
import com.tecsolutions.Veterinaria.model.Usuario;
import com.tecsolutions.Veterinaria.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GoogleOauth2SuccessHandlerTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private Authentication authentication;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private GoogleOauth2SuccessHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GoogleOauth2SuccessHandler(usuarioRepository, jwtUtil, objectMapper);
    }

    @Test
    void unverifiedEmailReturns401WithDetail() throws Exception {
        OAuth2User user = new DefaultOAuth2User(List.of(),
                Map.of("email", "vet@sirbull.com", "email_verified", false), "email");
        when(authentication.getPrincipal()).thenReturn(user);

        MockHttpServletResponse response = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication);

        assertEquals(401, response.getStatus());
        JsonNode json = objectMapper.readTree(response.getContentAsString());
        assertEquals("Correo de Google no verificado", json.get("detail").asText());
    }

    @Test
    void unknownUserReturns403WithDetail() throws Exception {
        OAuth2User user = new DefaultOAuth2User(List.of(),
                Map.of("email", "missing@sirbull.com", "email_verified", true), "email");
        when(authentication.getPrincipal()).thenReturn(user);
        when(usuarioRepository.findByEmailIgnoreCase("missing@sirbull.com")).thenReturn(Optional.empty());

        MockHttpServletResponse response = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication);

        assertEquals(403, response.getStatus());
        JsonNode json = objectMapper.readTree(response.getContentAsString());
        assertEquals("Usuario no encontrado. Solicita al administrador que registre tu correo",
                json.get("detail").asText());
    }

    @Test
    void inactiveUserReturns403WithDetail() throws Exception {
        OAuth2User user = new DefaultOAuth2User(List.of(),
                Map.of("email", "inactive@sirbull.com", "email_verified", true), "email");
        when(authentication.getPrincipal()).thenReturn(user);
        Usuario inactive = new Usuario(1L, "inactive", "hash", RolEnum.VETERINARIO, false, "inactive@sirbull.com");
        when(usuarioRepository.findByEmailIgnoreCase("inactive@sirbull.com")).thenReturn(Optional.of(inactive));

        MockHttpServletResponse response = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication);

        assertEquals(403, response.getStatus());
        JsonNode json = objectMapper.readTree(response.getContentAsString());
        assertEquals("Usuario inactivo", json.get("detail").asText());
    }

    @Test
    void activeUserReturns200WithTokenDto() throws Exception {
        OAuth2User user = new DefaultOAuth2User(List.of(),
                Map.of("email", "vet@sirbull.com", "email_verified", true), "email");
        when(authentication.getPrincipal()).thenReturn(user);
        Usuario active = new Usuario(1L, "vet1", "hash", RolEnum.VETERINARIO, true, "vet@sirbull.com");
        when(usuarioRepository.findByEmailIgnoreCase("vet@sirbull.com")).thenReturn(Optional.of(active));
        when(jwtUtil.generateToken("vet1", "Veterinario")).thenReturn("jwt-token-123");

        MockHttpServletResponse response = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication);

        assertEquals(200, response.getStatus());
        JsonNode json = objectMapper.readTree(response.getContentAsString());
        assertEquals("jwt-token-123", json.get("access_token").asText());
        assertEquals("bearer", json.get("token_type").asText());
    }
}
