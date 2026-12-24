package com.example.client_mobile.protocol.payload;

public class LoginResponse {
    public boolean success;
    public String message;
    public long userId;
    /** Комната, в которой игрок был до разрыва соединения; -1 если комнаты нет. */
    public long roomId = -1;

    public LoginResponse() {}
    public LoginResponse(boolean success, String message, long userId) {
        this.success = success;
        this.message = message;
        this.userId = userId;
    }

    @Override
    public String toString() {
        return "LoginResponse{success=" + success +
                ", message='" + message + '\'' +
                ", userId=" + userId +
                ", roomId=" + roomId + '}';
    }
}