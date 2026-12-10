package com.isswu.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class JwtTokensTests {

    private static final String SECRET = "unit-test-secret-unit-test-secret-1234";

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "too-short-secret"})
    void refusesToStartWithoutLongEnoughSecret(String secret) {
        assertThatThrownBy(() -> new JwtTokens(secret))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void issuesTokenThatExpiresInSevenDays() {
        JwtTokens tokens = new JwtTokens(SECRET);

        String token = tokens.issue(7);

        assertThat(tokens.userId(token)).hasValue(7);
        var claims = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .build()
                .parseSignedClaims(token)
                .getPayload();
        assertThat(Duration.between(claims.getIssuedAt().toInstant(), claims.getExpiration().toInstant()))
                .isEqualTo(Duration.ofDays(7));
    }
}
