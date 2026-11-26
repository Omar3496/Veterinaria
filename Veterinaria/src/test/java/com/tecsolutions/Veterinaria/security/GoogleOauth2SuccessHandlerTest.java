package com.tecsolutions.Veterinaria.security;

import com.tecsolutions.Veterinaria.model.Cliente;
import com.tecsolutions.Veterinaria.model.RolEnum;
import com.tecsolutions.Veterinaria.model.Usuario;
import com.tecsolutions.Veterinaria.repository.ClienteRepository;
import com.tecsolutions.Veterinaria.repository.UsuarioRepository;
import com.tecsolutions.Veterinaria.services.AuditoriaService;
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

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GoogleOauth2SuccessHandlerTest {

    private static final String FRONTEND_URL = "http://localhost:5173";

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private AuditoriaService auditoriaService;

    @Mock
    private Authentication authentication;

    private GoogleOauth2SuccessHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GoogleOauth2SuccessHandler(usuarioRepository, clienteRepository, jwtUtil, auditoriaService, FRONTEND_URL);
    }

    @Test
    void unverifiedEmailRedirectsToLoginWithOauthError() throws Exception {
        OAuth2User user = new DefaultOAuth2User(List.of(),
                Map.of("email", "vet@sirbull.com", "email_verified", false), "email");
        when(authentication.getPrincipal()).thenReturn(user);

        MockHttpServletResponse response = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication);

        assertEquals(302, response.getStatus());
        assertEquals(FRONTEND_URL + "/login?oauth_error=" + encode("Correo de Google no verificado"),
                response.getRedirectedUrl());
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void newUserAutoProvisionsClienteAndLinksWalkInCliente() throws Exception {
        OAuth2User user = new DefaultOAuth2User(List.of(),
                Map.of("email", "Ana.Perez@Gmail.com", "email_verified", true), "email");
        when(authentication.getPrincipal()).thenReturn(user);
        when(usuarioRepository.findByEmailIgnoreCase("ana.perez@gmail.com")).thenReturn(Optional.empty());
        when(usuarioRepository.existsByUsername("ana.perez")).thenReturn(true);
        when(usuarioRepository.existsByUsername("ana.perez1")).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            u.setId(42L);
            return u;
        });

        Cliente walkIn = new Cliente();
        walkIn.setId(7L);
        walkIn.setEmail("ana.perez@gmail.com");
        when(clienteRepository.findFirstByEmailIgnoreCaseAndUsuarioIsNull("ana.perez@gmail.com"))
                .thenReturn(Optional.of(walkIn));
        when(jwtUtil.generateToken("ana.perez1", "Cliente")).thenReturn("jwt-new-42");

        MockHttpServletResponse response = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication);

        assertEquals(302, response.getStatus());
        assertEquals(FRONTEND_URL + "/oauth2/callback#token=jwt-new-42", response.getRedirectedUrl());
        assertEquals(42L, walkIn.getUsuario().getId());
        assertNull(walkIn.getUsuario().getHashedPassword());
        assertEquals(RolEnum.CLIENTE, walkIn.getUsuario().getRol());
        verify(clienteRepository).save(walkIn);
        verify(auditoriaService).registrarAccion(eq(walkIn.getUsuario()), eq("LOGIN"), eq("/login/oauth2/code/google"),
                isNull(), anyString());
    }

    @Test
    void inactiveUserRedirectsToLoginWithOauthError() throws Exception {
        OAuth2User user = new DefaultOAuth2User(List.of(),
                Map.of("email", "inactive@sirbull.com", "email_verified", true), "email");
        when(authentication.getPrincipal()).thenReturn(user);
        Usuario inactive = new Usuario(1L, "inactive", "hash", RolEnum.VETERINARIO, false, "inactive@sirbull.com");
        when(usuarioRepository.findByEmailIgnoreCase("inactive@sirbull.com")).thenReturn(Optional.of(inactive));

        MockHttpServletResponse response = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication);

        assertEquals(302, response.getStatus());
        assertEquals(FRONTEND_URL + "/login?oauth_error=" + encode("Usuario inactivo"),
                response.getRedirectedUrl());
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void activeUserRecordsAuditoriaAndRedirectsWithTokenFragment() throws Exception {
        OAuth2User user = new DefaultOAuth2User(List.of(),
                Map.of("email", "vet@sirbull.com", "email_verified", true), "email");
        when(authentication.getPrincipal()).thenReturn(user);
        Usuario active = new Usuario(1L, "vet1", "hash", RolEnum.VETERINARIO, true, "vet@sirbull.com");
        when(usuarioRepository.findByEmailIgnoreCase("vet@sirbull.com")).thenReturn(Optional.of(active));
        when(jwtUtil.generateToken("vet1", "Veterinario")).thenReturn("jwt-token-123");

        MockHttpServletResponse response = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication);

        assertEquals(302, response.getStatus());
        assertEquals(FRONTEND_URL + "/oauth2/callback#token=jwt-token-123", response.getRedirectedUrl());
        verify(auditoriaService).registrarAccion(eq(active), eq("LOGIN"), eq("/login/oauth2/code/google"), isNull(),
                anyString());
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
