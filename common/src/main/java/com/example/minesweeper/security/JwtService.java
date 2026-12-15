package com.example.minesweeper.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/**
 * Единая реализация JWT для web-сервера и игрового сервера.
 *
 * Секрет хешируется SHA-256, поэтому в конфиге можно хранить строку любой
 * длины, а HS256 всегда получает ключ нужного размера.
 */
public final class JwtService {

    public static final String DEFAULT_SECRET =
            "minesweeper-dev-secret-change-me-in-production-2026";

    private final SecretKey key;
    private final Duration ttl;

    public JwtService(String secret) {
        this(secret, Duration.ofHours(12));
    }

    public JwtService(String secret, Duration ttl) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("JWT secret must not be blank");
        }
        if (ttl == null || ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("JWT TTL must be positive");
        }
        this.key = Keys.hmacShaKeyFor(sha256(secret));
        this.ttl = ttl;
    }

    public long ttlSeconds() {
        return ttl.toSeconds();
    }

    public String issue(long userId, String username, String role) {
        Instant now = Instant.now();
        Instant exp = now.plus(ttl);
        return Jwts.builder()
                .subject(Long.toString(userId))
                .claim("username", username)
                .claim("role", role == null ? "USER" : role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public TokenClaims parse(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Токен не указан");
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token.trim())
                    .getPayload();

            long userId = Long.parseLong(claims.getSubject());
            String username = claims.get("username", String.class);
            String role = claims.get("role", String.class);
            Date expiration = claims.getExpiration();
            if (username == null || username.isBlank() || expiration == null) {
                throw new IllegalArgumentException("В токене нет обязательных данных");
            }
            return new TokenClaims(userId, username,
                    role == null ? "USER" : role,
                    expiration.toInstant());
        } catch (JwtException | NumberFormatException e) {
            throw new IllegalArgumentException("Недействительный токен: " + e.getMessage(), e);
        }
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
