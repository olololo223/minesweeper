package com.example.minesweeper.server;

import com.example.minesweeper.security.JwtService;

import java.time.Duration;

/**
 * Конфигурация JWT для игрового сервера. Секрет должен совпадать с web-сервером.
 */
public final class AuthConfig {

    private static final String SECRET = firstNonBlank(
            System.getProperty("jwt.secret"),
            System.getenv("MINESWEEPER_JWT_SECRET"),
            JwtService.DEFAULT_SECRET);

    private static final long TTL_HOURS = Long.getLong("jwt.ttlHours", 12L);

    private static final JwtService JWT =
            new JwtService(SECRET, Duration.ofHours(TTL_HOURS));

    private AuthConfig() {}

    public static JwtService jwt() {
        return JWT;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) return value;
        }
        return JwtService.DEFAULT_SECRET;
    }
}
