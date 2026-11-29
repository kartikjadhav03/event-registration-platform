
package com.event_registration_platform.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

@Component
public class JwtUtil {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private long expiration;

    private static final long REFRESH_TOKEN_EXPIRATION =
            604800000L; // 7 days

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(
                secret.getBytes(StandardCharsets.UTF_8)
        );
    }

    // Generate Access Token
    public String generateToken(String email, String role) {
        long now = System.currentTimeMillis();

        return Jwts.builder()
                .subject(email)
                .claim("role", role)
                .claim("type", "ACCESS")
                .issuedAt(new Date(now))
                .expiration(new Date(now + expiration))
                .signWith(getSigningKey())
                .compact();
    }

    // Generate Refresh Token
    public String generateRefreshToken(String email) {
        long now = System.currentTimeMillis();

        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(email)
                .claim("type", "REFRESH")
                .issuedAt(new Date(now))
                .expiration(new Date(now + REFRESH_TOKEN_EXPIRATION))
                .signWith(getSigningKey())
                .compact();
    }

    // Extract all claims
    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    // Extract Email
    public String extractEmail(String token) {
        return extractAllClaims(token).getSubject();
    }

    // Extract Role
    public String extractRole(String token) {
        return extractAllClaims(token).get("role", String.class);
    }

    // Extract JWT ID
    public String extractTokenId(String token) {
        return extractAllClaims(token).getId();
    }

    // Extract Refresh Token Expiry
    public Date extractExpiration(String token) {
        return extractAllClaims(token).getExpiration();
    }

    // Check Access Token
    public boolean isAccessTokenValid(String token) {
        try {
            Claims claims = extractAllClaims(token);

            return "ACCESS".equals(
                    claims.get("type", String.class)
            ) && claims.getSubject() != null;

        } catch (Exception e) {
            return false;
        }
    }

    // Check Refresh Token
    public boolean isRefreshTokenValid(String token) {
        try {
            Claims claims = extractAllClaims(token);

            return "REFRESH".equals(
                    claims.get("type", String.class)
            )
                    && claims.getSubject() != null
                    && claims.getId() != null;

        } catch (Exception e) {
            return false;
        }
    }

    public boolean isTokenValid(String token) {
        return isAccessTokenValid(token)
                || isRefreshTokenValid(token);
    }
}
