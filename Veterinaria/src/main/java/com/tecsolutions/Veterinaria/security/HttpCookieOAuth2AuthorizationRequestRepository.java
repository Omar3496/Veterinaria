package com.tecsolutions.Veterinaria.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Component
public class HttpCookieOAuth2AuthorizationRequestRepository
        implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {

    public static final String OAUTH2_AUTH_REQUEST_COOKIE_NAME = "OAUTH2_AUTH_REQUEST";
    private static final int COOKIE_EXPIRE_SECONDS = 180;
    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private final ObjectMapper objectMapper;
    private final byte[] signingKey;

    public HttpCookieOAuth2AuthorizationRequestRepository(
            ObjectMapper objectMapper,
            @Value("${jwt.secret:${SECRET_KEY:}}") String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT secret key (jwt.secret or SECRET_KEY) must be configured.");
        }
        this.objectMapper = objectMapper;
        this.signingKey = secret.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
        return getCookieValue(request, OAUTH2_AUTH_REQUEST_COOKIE_NAME)
                .map(this::deserialize)
                .orElse(null);
    }

    @Override
    public void saveAuthorizationRequest(OAuth2AuthorizationRequest authorizationRequest, HttpServletRequest request,
            HttpServletResponse response) {
        if (authorizationRequest == null) {
            deleteCookie(request, response);
            return;
        }
        writeCookie(request, response, serialize(authorizationRequest), COOKIE_EXPIRE_SECONDS);
    }

    @Override
    public OAuth2AuthorizationRequest removeAuthorizationRequest(HttpServletRequest request,
            HttpServletResponse response) {
        OAuth2AuthorizationRequest authorizationRequest = loadAuthorizationRequest(request);
        deleteCookie(request, response);
        return authorizationRequest;
    }

    public void deleteCookie(HttpServletRequest request, HttpServletResponse response) {
        writeCookie(request, response, "", 0);
    }

    private void writeCookie(HttpServletRequest request, HttpServletResponse response, String value, long maxAge) {
        ResponseCookie cookie = ResponseCookie.from(OAUTH2_AUTH_REQUEST_COOKIE_NAME, value)
                .path("/")
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Lax")
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private Optional<String> getCookieValue(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        return Arrays.stream(cookies)
                .filter(c -> name.equals(c.getName()) && c.getValue() != null && !c.getValue().isBlank())
                .map(Cookie::getValue)
                .findFirst();
    }

    private String serialize(OAuth2AuthorizationRequest req) {
        StoredAuthRequest payload = new StoredAuthRequest(
                req.getAuthorizationUri(),
                req.getClientId(),
                req.getRedirectUri(),
                req.getScopes(),
                req.getState(),
                req.getAdditionalParameters(),
                req.getAuthorizationRequestUri(),
                req.getAttributes()
        );
        byte[] json = objectMapper.writeValueAsBytes(payload);
        String encodedPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(json);
        String signature = Base64.getUrlEncoder().withoutPadding().encodeToString(hmac(encodedPayload));
        return encodedPayload + "." + signature;
    }

    private OAuth2AuthorizationRequest deserialize(String cookieValue) {
        try {
            int dot = cookieValue.indexOf('.');
            if (dot <= 0 || dot != cookieValue.lastIndexOf('.')) {
                return null;
            }
            String encodedPayload = cookieValue.substring(0, dot);
            byte[] providedSig = Base64.getUrlDecoder().decode(cookieValue.substring(dot + 1));
            if (!MessageDigest.isEqual(hmac(encodedPayload), providedSig)) {
                return null;
            }
            byte[] json = Base64.getUrlDecoder().decode(encodedPayload);
            StoredAuthRequest stored = objectMapper.readValue(json, StoredAuthRequest.class);
            OAuth2AuthorizationRequest.Builder builder = OAuth2AuthorizationRequest.authorizationCode()
                    .authorizationUri(stored.authorizationUri())
                    .clientId(stored.clientId())
                    .redirectUri(stored.redirectUri())
                    .state(stored.state())
                    .authorizationRequestUri(stored.authorizationRequestUri());
            if (stored.scopes() != null) {
                builder.scopes(stored.scopes());
            }
            if (stored.additionalParameters() != null) {
                builder.additionalParameters(stored.additionalParameters());
            }
            if (stored.attributes() != null) {
                builder.attributes(stored.attributes());
            }
            return builder.build();
        } catch (Exception ex) {
            return null;
        }
    }

    private byte[] hmac(String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(signingKey, HMAC_ALGORITHM));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC-SHA256 unavailable", ex);
        }
    }

    private record StoredAuthRequest(
            String authorizationUri,
            String clientId,
            String redirectUri,
            Set<String> scopes,
            String state,
            Map<String, Object> additionalParameters,
            String authorizationRequestUri,
            Map<String, Object> attributes
    ) {
    }
}
