package com.example.client_mobile.protocol.payload;

public class LoginRequest {
    /** JWT, выданный web-сервером. */
    public String token;

    /**
     * Оставлены для обратной совместимости со старыми клиентами.
     * Игровой сервер использует их только при включённом legacy-режиме.
     */
    public String username;
    public String password;

    public LoginRequest() {}

    public LoginRequest(String username, String password) {
        this.username = username;
        this.password = password;
    }

    public LoginRequest(String token) {
        this.token = token;
    }
}