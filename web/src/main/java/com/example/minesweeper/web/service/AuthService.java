package com.example.minesweeper.web.service;

import com.example.minesweeper.security.JwtService;
import com.example.minesweeper.web.dto.ApiDtos;
import com.example.minesweeper.web.model.UserEntity;
import com.example.minesweeper.web.repo.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository users,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public ApiDtos.AuthResponse register(ApiDtos.RegisterRequest request) {
        String username = normalizeUsername(request.username());
        if (users.existsByUsername(username)) {
            throw new ApiException(HttpStatus.CONFLICT, "Имя уже занято");
        }

        UserEntity user = new UserEntity();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole("USER");
        user = users.save(user);

        return buildAuthResponse(user);
    }

    @Transactional(readOnly = true)
    public ApiDtos.AuthResponse login(ApiDtos.LoginRequest request) {
        String username = normalizeUsername(request.username());
        UserEntity user = users.findByUsername(username)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED, "Пользователь не найден"));

        if (user.getPasswordHash() == null
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Неверный пароль");
        }

        return buildAuthResponse(user);
    }

    @Transactional(readOnly = true)
    public UserEntity requireUser(long userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "Пользователь не найден"));
    }

    public ApiDtos.UserSummary summary(UserEntity user) {
        return new ApiDtos.UserSummary(
                user.getId(), user.getUsername(), user.getRole(), user.getCreatedAt());
    }

    private ApiDtos.AuthResponse buildAuthResponse(UserEntity user) {
        String token = jwtService.issue(user.getId(), user.getUsername(), user.getRole());
        return new ApiDtos.AuthResponse(
                token, "Bearer", jwtService.ttlSeconds(), summary(user));
    }

    private static String normalizeUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Имя пользователя обязательно");
        }
        return username.trim();
    }
}
