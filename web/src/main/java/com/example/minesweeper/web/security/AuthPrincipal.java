package com.example.minesweeper.web.security;

public record AuthPrincipal(long userId, String username, String role) {
}
