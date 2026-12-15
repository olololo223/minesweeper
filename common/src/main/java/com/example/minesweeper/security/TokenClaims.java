package com.example.minesweeper.security;

import java.time.Instant;

/**
 * Проверенные данные access-токена.
 */
public record TokenClaims(long userId, String username, String role, Instant expiresAt) {
}
