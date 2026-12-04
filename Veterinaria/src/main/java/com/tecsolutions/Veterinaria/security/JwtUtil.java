package com.tecsolutions.Veterinaria.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Locale;
import java.util.function.Function;

@Component
public class JwtUtil {

    private static final int MIN_SECRET_BYTES = 32;
    private static final int MIN_DISTINCT_CHARS = 8;
    private static final long DEFAULT_EXPIRATION_MS = 86_400_000L;

    private final SecretKey signingKey;
    private final long expirationTime;

    public JwtUtil(
            @Value("${jwt.secret:${SECRET_KEY:}}") String secretKey,
            @Value("${jwt.expiration:86400000}") long expirationTime) {
        validateSecretKey(secretKey);
        this.signingKey = Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
        this.expirationTime = expirationTime > 0 ? expirationTime : DEFAULT_EXPIRATION_MS;
    }

    private static void validateSecretKey(String secretKey) {
        if (secretKey == null || secretKey.isBlank()) {
            throw new IllegalStateException("JWT secret key (jwt.secret or SECRET_KEY) must be configured.");
        }
        String normalized = secretKey.trim().toLowerCase(Locale.ROOT);
        if (normalized.contains("fallback") || normalized.equals("changeme") || normalized.equals("secret")) {
            throw new IllegalStateException("Insecure fallback JWT secret key is not permitted.");
        }
        if (secretKey.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT secret key must be at least 32 bytes (256 bits) for HmacSHA256.");
        }
        if (secretKey.chars().distinct().count() < MIN_DISTINCT_CHARS) {
            throw new IllegalStateException("JWT secret key does not meet minimum entropy requirements.");
        }
    }

    public String generateToken(String username, String rol) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(username)
                .claim("rol", rol)
                .issuedAt(new Date(now))
                .expiration(new Date(now + expirationTime))
                .signWith(signingKey)
                .compact();
    }

    public boolean validateToken(String token) {
        try {
            if (token == null || token.isBlank()) {
                return false;
            }
            Claims claims = extractAllClaims(token);
            return claims.getSubject() != null
                    && claims.getExpiration() != null
                    && !claims.getExpiration().before(new Date());
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    public String getUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public String getRole(String token) {
        return extractClaim(token, claims -> claims.get("rol", String.class));
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
