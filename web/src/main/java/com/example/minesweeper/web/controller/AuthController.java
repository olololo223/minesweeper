package com.example.minesweeper.web.controller;

import com.example.minesweeper.web.dto.ApiDtos;
import com.example.minesweeper.web.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiDtos.AuthResponse> register(
            @Valid @RequestBody ApiDtos.RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(authService.register(request));
    }

    @PostMapping("/login")
    public ApiDtos.AuthResponse login(
            @Valid @RequestBody ApiDtos.LoginRequest request) {
        return authService.login(request);
    }
}
