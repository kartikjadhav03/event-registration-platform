package com.event_registration_platform;

import com.event_registration_platform.util.JwtUtil;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertFalse;

class JwtUtilTest {

    private JwtUtil jwtUtil;

    private final String secret =
            "my-test-secret-key-for-jwt-testing-123456789";

    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil();

        ReflectionTestUtils.setField(jwtUtil, "secret", secret);

        signingKey = Keys.hmacShaKeyFor(
                secret.getBytes(StandardCharsets.UTF_8)
        );
    }

    @Test
    void expiredRefreshTokenShouldBeInvalid() {

        long now = System.currentTimeMillis();

        String expiredToken = Jwts.builder()
                .subject("test@example.com")
                .claim("type", "REFRESH")
                .issuedAt(new Date(now - 20000))
                .expiration(new Date(now - 10000))
                .signWith(signingKey)
                .compact();

        assertFalse(jwtUtil.isRefreshTokenValid(expiredToken));
    }
    @Test
    void accessTokenShouldBeInvalidAsRefreshToken() {

        long now = System.currentTimeMillis();

        String accessToken = Jwts.builder()
                .subject("test@example.com")
                .claim("type", "ACCESS")
                .issuedAt(new Date(now))
                .expiration(new Date(now + 60000))
                .signWith(signingKey)
                .compact();

        assertFalse(jwtUtil.isRefreshTokenValid(accessToken));
    }

    @Test
    void refreshTokenWithInvalidSignatureShouldBeRejected() {

        String wrongSecret =
                "another-test-secret-key-for-jwt-testing-123456";

        SecretKey wrongSigningKey = Keys.hmacShaKeyFor(
                wrongSecret.getBytes(StandardCharsets.UTF_8)
        );

        long now = System.currentTimeMillis();

        String token = Jwts.builder()
                .subject("test@example.com")
                .claim("type", "REFRESH")
                .issuedAt(new Date(now))
                .expiration(new Date(now + 60000))
                .signWith(wrongSigningKey)
                .compact();

        assertFalse(jwtUtil.isRefreshTokenValid(token));
    }
}
