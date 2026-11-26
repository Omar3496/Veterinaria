package com.tecsolutions.Veterinaria;

import com.tecsolutions.Veterinaria.model.Auditoria;
import com.tecsolutions.Veterinaria.model.Cliente;
import com.tecsolutions.Veterinaria.model.RolEnum;
import com.tecsolutions.Veterinaria.model.Usuario;
import com.tecsolutions.Veterinaria.repository.AuditoriaRepository;
import com.tecsolutions.Veterinaria.repository.ClienteRepository;
import com.tecsolutions.Veterinaria.repository.PasswordResetTokenRepository;
import com.tecsolutions.Veterinaria.repository.UsuarioRepository;
import com.tecsolutions.Veterinaria.security.HttpCookieOAuth2AuthorizationRequestRepository;
import com.tecsolutions.Veterinaria.security.JwtUtil;
import com.tecsolutions.Veterinaria.security.RateLimitingFilter;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.endpoint.OAuth2AccessTokenResponseClient;
import org.springframework.security.oauth2.client.endpoint.OAuth2AuthorizationCodeGrantRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.endpoint.OAuth2AccessTokenResponse;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoderFactory;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@Import(GoogleOidcLoginIntegrationTests.OidcStubConfig.class)
public class GoogleOidcLoginIntegrationTests {

    private static volatile String stubEmail = "vet@sirbull.pe";
    private static volatile boolean stubEmailVerified = true;
    private static volatile String stubNonce = "";

    @TestConfiguration
    static class OidcStubConfig {

        @Bean
        @Primary
        OAuth2AccessTokenResponseClient<OAuth2AuthorizationCodeGrantRequest> stubTokenResponseClient() {
            return grantRequest -> OAuth2AccessTokenResponse.withToken("mock-access-token")
                    .tokenType(OAuth2AccessToken.TokenType.BEARER)
                    .expiresIn(3600)
                    .additionalParameters(Map.of("id_token", "mock-id-token"))
                    .build();
        }

        @Bean
        @Primary
        JwtDecoderFactory<ClientRegistration> stubJwtDecoderFactory() {
            return clientRegistration -> token -> Jwt.withTokenValue(token)
                    .header("alg", "none")
                    .subject("google-sub-123")
                    .issuer("https://accounts.google.com")
                    .audience(List.of(clientRegistration.getClientId()))
                    .issuedAt(Instant.now().minusSeconds(5))
                    .expiresAt(Instant.now().plusSeconds(300))
                    .claim("nonce", stubNonce)
                    .claim("email", stubEmail)
                    .claim("email_verified", stubEmailVerified)
                    .build();
        }

        @Bean
        @Primary
        OAuth2UserService<OidcUserRequest, OidcUser> stubOidcUserService() {
            return userRequest -> {
                OidcIdToken idToken = userRequest.getIdToken();
                return new DefaultOidcUser(List.of(), idToken, "email");
            };
        }
    }

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private AuditoriaRepository auditoriaRepository;

    @Autowired
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private RateLimitingFilter rateLimitingFilter;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        rateLimitingFilter.reset();
        passwordResetTokenRepository.deleteAll();
        auditoriaRepository.deleteAll();
        clienteRepository.deleteAll();
        usuarioRepository.deleteAll();

        usuarioRepository.save(new Usuario(null, "vet", passwordEncoder.encode("vet123"),
                RolEnum.VETERINARIO, true, "vet@sirbull.pe"));
        usuarioRepository.save(new Usuario(null, "inactive", passwordEncoder.encode("inact123"),
                RolEnum.RECEPCIONISTA, false, "inactive@sirbull.pe"));
    }

    @Test
    void authorizationEndpointSetsStatelessHttpOnlySameSiteLaxCookieWithoutSession() throws Exception {
        MvcResult result = mockMvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string(HttpHeaders.LOCATION, startsWith("https://accounts.google.com/")))
                .andReturn();

        List<String> setCookies = result.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        String authCookie = setCookies.stream()
                .filter(c -> c.startsWith(HttpCookieOAuth2AuthorizationRequestRepository.OAUTH2_AUTH_REQUEST_COOKIE_NAME + "="))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing OAUTH2_AUTH_REQUEST cookie"));

        assertTrue(authCookie.contains("HttpOnly"), "Cookie must be HttpOnly");
        assertTrue(authCookie.contains("SameSite=Lax"), "Cookie must be SameSite=Lax");
        assertFalse(authCookie.contains("Secure"), "HTTP request should not set Secure flag");
        assertFalse(setCookies.stream().anyMatch(c -> c.startsWith("JSESSIONID=")), "Must remain stateless");
        assertNull(result.getRequest().getSession(false), "Must not create HTTP session");
    }

    @Test
    void activeExistingUserCallbackLogsAuditoriaAndRedirectsWithJwtFragment() throws Exception {
        stubEmail = "vet@sirbull.pe";
        stubEmailVerified = true;

        AuthStart start = initiateGoogleAuth();

        MvcResult callbackResult = performCallback(start)
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string(HttpHeaders.LOCATION, startsWith("http://localhost:5173/oauth2/callback#token=")))
                .andReturn();

        String location = callbackResult.getResponse().getHeader(HttpHeaders.LOCATION);
        assertNotNull(location);
        String token = location.substring(location.indexOf("#token=") + "#token=".length());

        assertTrue(jwtUtil.validateToken(token));
        assertEquals("vet", jwtUtil.getUsername(token));
        assertEquals("Veterinario", jwtUtil.extractClaim(token, claims -> claims.get("rol", String.class)));

        List<Auditoria> logs = auditoriaRepository.findTop100ByOrderByTimestampDesc();
        assertEquals(1, logs.size());
        assertEquals("LOGIN", logs.get(0).getAccion());
        assertEquals("vet", logs.get(0).getUsuario().getUsername());

        assertCookieCleared(callbackResult);
        assertNull(callbackResult.getRequest().getSession(false));
    }

    @Test
    void inactiveUserRedirectsToLoginWithOauthErrorAndNoAuditoria() throws Exception {
        stubEmail = "inactive@sirbull.pe";
        stubEmailVerified = true;

        AuthStart start = initiateGoogleAuth();

        MvcResult callbackResult = performCallback(start)
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string(HttpHeaders.LOCATION,
                        "http://localhost:5173/login?oauth_error=" + encode("Usuario inactivo")))
                .andReturn();

        assertTrue(auditoriaRepository.findTop100ByOrderByTimestampDesc().isEmpty());
        assertCookieCleared(callbackResult);
    }

    @Test
    void unverifiedEmailRedirectsToLoginWithOauthError() throws Exception {
        stubEmail = "vet@sirbull.pe";
        stubEmailVerified = false;

        AuthStart start = initiateGoogleAuth();

        MvcResult callbackResult = performCallback(start)
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string(HttpHeaders.LOCATION,
                        "http://localhost:5173/login?oauth_error=" + encode("Correo de Google no verificado")))
                .andReturn();

        assertTrue(auditoriaRepository.findTop100ByOrderByTimestampDesc().isEmpty());
        assertCookieCleared(callbackResult);
    }

    @Test
    void oauthFailureRedirectsToLoginAndClearsCookie() throws Exception {
        AuthStart start = initiateGoogleAuth();

        MvcResult callbackResult = mockMvc.perform(get("/login/oauth2/code/google")
                        .param("error", "access_denied")
                        .param("state", start.state())
                        .cookie(start.cookie()))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string(HttpHeaders.LOCATION,
                        containsString("http://localhost:5173/login?oauth_error=")))
                .andReturn();

        assertCookieCleared(callbackResult);
    }

    @Test
    void tamperedAuthRequestCookieIsRejectedWithoutError() throws Exception {
        AuthStart start = initiateGoogleAuth();
        Cookie tampered = new Cookie(
                HttpCookieOAuth2AuthorizationRequestRepository.OAUTH2_AUTH_REQUEST_COOKIE_NAME,
                start.cookie().getValue() + "tampered"
        );

        MvcResult callbackResult = mockMvc.perform(get("/login/oauth2/code/google")
                        .param("code", "mock-auth-code")
                        .param("state", start.state())
                        .cookie(tampered))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string(HttpHeaders.LOCATION,
                        containsString("http://localhost:5173/login?oauth_error=")))
                .andReturn();

        assertCookieCleared(callbackResult);
    }

    @Test
    void registroClienteRejectsDuplicateEmailCaseInsensitivelyAndNormalizesStoredEmail() throws Exception {
        mockMvc.perform(post("/api/registro-cliente")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "dupemail1",
                                  "password": "Password123!",
                                  "nombre": "Dup One",
                                  "dni": "44556677",
                                  "telefono": "911222333",
                                  "email": "VET@sirbull.pe"
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/registro-cliente")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "normuser",
                                  "password": "Password123!",
                                  "nombre": "Norm User",
                                  "dni": "55667788",
                                  "telefono": "922333444",
                                  "email": "  Norm.User@Example.COM "
                                }
                                """))
                .andExpect(status().isOk());

        Usuario saved = usuarioRepository.findByUsername("normuser").orElseThrow();
        assertEquals("norm.user@example.com", saved.getEmail());
    }

    @Test
    void passwordlessGoogleUserCannotLoginWithLocalTokenEndpoint() throws Exception {
        usuarioRepository.save(new Usuario(null, "googleuser", null,
                RolEnum.CLIENTE, true, "googleuser@sirbull.pe"));

        mockMvc.perform(post("/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", "googleuser")
                        .param("password", ""))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", "googleuser@sirbull.pe")
                        .param("password", "anything"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void newVerifiedGoogleUserAutoProvisionsClienteUsuarioAndLogsIn() throws Exception {
        stubEmail = "New.User+1@gmail.com";
        stubEmailVerified = true;

        AuthStart start = initiateGoogleAuth();

        MvcResult callbackResult = performCallback(start)
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string(HttpHeaders.LOCATION, startsWith("http://localhost:5173/oauth2/callback#token=")))
                .andReturn();

        String location = callbackResult.getResponse().getHeader(HttpHeaders.LOCATION);
        assertNotNull(location);
        String token = location.substring(location.indexOf("#token=") + "#token=".length());

        assertTrue(jwtUtil.validateToken(token));
        assertEquals("Cliente", jwtUtil.extractClaim(token, claims -> claims.get("rol", String.class)));

        Usuario provisioned = usuarioRepository.findByEmailIgnoreCase("new.user+1@gmail.com").orElseThrow();
        assertTrue(Boolean.TRUE.equals(provisioned.getIsActive()));
        assertEquals(RolEnum.CLIENTE, provisioned.getRol());
        assertNull(provisioned.getHashedPassword());
        assertEquals("new.user+1@gmail.com", provisioned.getEmail());
        assertEquals(provisioned.getUsername(), jwtUtil.getUsername(token));

        List<Auditoria> logs = auditoriaRepository.findTop100ByOrderByTimestampDesc();
        assertEquals(1, logs.size());
        assertEquals("LOGIN", logs.get(0).getAccion());
        assertEquals(provisioned.getId(), logs.get(0).getUsuario().getId());
        assertCookieCleared(callbackResult);
    }

    @Test
    void usernameCollisionAppendsNumericSuffix() throws Exception {
        usuarioRepository.save(new Usuario(null, "maria", passwordEncoder.encode("secret"),
                RolEnum.CLIENTE, true, "other@sirbull.pe"));
        stubEmail = "maria@gmail.com";
        stubEmailVerified = true;

        AuthStart start = initiateGoogleAuth();

        performCallback(start)
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string(HttpHeaders.LOCATION, startsWith("http://localhost:5173/oauth2/callback#token=")));

        Usuario provisioned = usuarioRepository.findByEmailIgnoreCase("maria@gmail.com").orElseThrow();
        assertEquals("maria1", provisioned.getUsername());
        assertEquals(RolEnum.CLIENTE, provisioned.getRol());
        assertNull(provisioned.getHashedPassword());
    }

    @Test
    void walkInClienteWithMatchingEmailIsAutoLinkedToNewUsuario() throws Exception {
        Cliente walkIn = new Cliente();
        walkIn.setDni("11223344");
        walkIn.setNombre("Walk In");
        walkIn.setTelefono("999888777");
        walkIn.setEmail("WalkIn@Gmail.com");
        walkIn.setUsuario(null);
        walkIn = clienteRepository.save(walkIn);

        stubEmail = "walkin@gmail.com";
        stubEmailVerified = true;

        AuthStart start = initiateGoogleAuth();

        performCallback(start)
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string(HttpHeaders.LOCATION, startsWith("http://localhost:5173/oauth2/callback#token=")));

        Usuario provisioned = usuarioRepository.findByEmailIgnoreCase("walkin@gmail.com").orElseThrow();
        Cliente reloaded = clienteRepository.findById(walkIn.getId()).orElseThrow();
        assertNotNull(reloaded.getUsuario());
        assertEquals(provisioned.getId(), reloaded.getUsuario().getId());
    }

    @Test
    void alreadyLinkedClienteIsNotOverwrittenOnNewGoogleLogin() throws Exception {
        Usuario owner = usuarioRepository.save(new Usuario(null, "owner", passwordEncoder.encode("secret"),
                RolEnum.CLIENTE, true, "owner@sirbull.pe"));
        Cliente linked = new Cliente();
        linked.setDni("22334455");
        linked.setNombre("Already Linked");
        linked.setTelefono("988777666");
        linked.setEmail("shared@gmail.com");
        linked.setUsuario(owner);
        linked = clienteRepository.save(linked);

        stubEmail = "shared@gmail.com";
        stubEmailVerified = true;

        AuthStart start = initiateGoogleAuth();

        performCallback(start)
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string(HttpHeaders.LOCATION, startsWith("http://localhost:5173/oauth2/callback#token=")));

        Usuario provisioned = usuarioRepository.findByEmailIgnoreCase("shared@gmail.com").orElseThrow();
        assertNotEquals(owner.getId(), provisioned.getId());
        Cliente reloaded = clienteRepository.findById(linked.getId()).orElseThrow();
        assertEquals(owner.getId(), reloaded.getUsuario().getId());
    }

    private ResultActions performCallback(AuthStart start) throws Exception {
        return mockMvc.perform(get("/login/oauth2/code/google")
                .param("code", "mock-auth-code")
                .param("state", start.state())
                .cookie(start.cookie()));
    }

    private AuthStart initiateGoogleAuth() throws Exception {
        MvcResult startResult = mockMvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        String location = startResult.getResponse().getHeader(HttpHeaders.LOCATION);
        assertNotNull(location);
        var queryParams = UriComponentsBuilder.fromUriString(location)
                .build()
                .getQueryParams();
        String rawState = queryParams.getFirst("state");
        assertNotNull(rawState);
        String state = URLDecoder.decode(rawState, StandardCharsets.UTF_8);
        String rawNonce = queryParams.getFirst("nonce");
        if (rawNonce != null) {
            stubNonce = URLDecoder.decode(rawNonce, StandardCharsets.UTF_8);
        }

        Cookie cookie = startResult.getResponse()
                .getCookie(HttpCookieOAuth2AuthorizationRequestRepository.OAUTH2_AUTH_REQUEST_COOKIE_NAME);
        assertNotNull(cookie);
        return new AuthStart(state, cookie);
    }

    private static void assertCookieCleared(MvcResult result) {
        List<String> setCookies = result.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        boolean cleared = setCookies.stream()
                .anyMatch(c -> c.startsWith(HttpCookieOAuth2AuthorizationRequestRepository.OAUTH2_AUTH_REQUEST_COOKIE_NAME + "=")
                        && c.contains("Max-Age=0"));
        assertTrue(cleared, "OAuth2 auth request cookie must be cleared");
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private record AuthStart(String state, Cookie cookie) {
    }
}
