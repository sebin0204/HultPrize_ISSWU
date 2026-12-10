package com.isswu.backend.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.OptionalLong;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 로그인 토큰(JWT) 발급과 확인. 토큰과 비밀키는 로그나 예외 메시지에 담지 않음. */
@Component
public class JwtTokens {

    static final Duration VALIDITY = Duration.ofDays(7);
    /** HS256에 필요한 최소 길이. */
    private static final int MIN_SECRET_BYTES = 32;

    private final SecretKey key;

    /** 기본값을 두지 않음. {@code JWT_SECRET}이 없거나 짧으면 서버를 시작하지 않음. */
    public JwtTokens(@Value("${JWT_SECRET:}") String secret) {
        byte[] bytes = secret.strip().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET이 없거나 너무 짧음. backend/.env 또는 환경 변수에 "
                    + MIN_SECRET_BYTES + "바이트 이상의 무작위 값을 설정해야 함 (backend/README.md 참고)");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
    }

    public String issue(long userId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(Long.toString(userId))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(VALIDITY)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /** 서명이 맞고 만료되지 않은 토큰이면 사용자 ID. */
    public OptionalLong userId(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            return claims.getExpiration() == null
                    ? OptionalLong.empty()
                    : OptionalLong.of(Long.parseLong(claims.getSubject()));
        } catch (JwtException | IllegalArgumentException e) {
            return OptionalLong.empty();
        }
    }
}
