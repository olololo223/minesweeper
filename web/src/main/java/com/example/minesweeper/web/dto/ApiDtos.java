package com.example.minesweeper.web.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDateTime;
import java.util.List;

public final class ApiDtos {

    private ApiDtos() {}

    public record RegisterRequest(
            @NotBlank(message = "Имя пользователя обязательно")
            @Size(min = 3, max = 50, message = "Имя должно быть от 3 до 50 символов")
            String username,

            @NotBlank(message = "Пароль обязателен")
            @Size(min = 4, max = 72, message = "Пароль должен быть от 4 до 72 символов")
            String password
    ) {}

    public record LoginRequest(
            @NotBlank(message = "Имя пользователя обязательно")
            String username,

            @NotBlank(message = "Пароль обязателен")
            String password
    ) {}

    public record UserSummary(
            long id,
            String username,
            String role,
            LocalDateTime createdAt
    ) {}

    public record AuthResponse(
            String token,
            String tokenType,
            long expiresIn,
            UserSummary user
    ) {}

    public record DifficultyStats(
            String difficulty,
            String mode,
            int totalGames,
            int wins,
            Integer bestTimeSeconds
    ) {}

    public record RecentGame(
            String difficulty,
            String mode,
            int durationSeconds,
            boolean win,
            LocalDateTime playedAt
    ) {}

    public record ModeTotals(
            String mode,
            int totalGames,
            int totalWins
    ) {}

    public record MpStats(
            long totalScore,
            int totalGames,
            int totalWins
    ) {}

    public record UserStatsResponse(
            long userId,
            String username,
            long totalGames,
            long totalWins,
            List<DifficultyStats> byDifficulty,
            List<RecentGame> recentGames,
            List<ModeTotals> modeTotals,
            MpStats multiplayer
    ) {}

    public record UserProfileResponse(
            UserSummary user,
            long totalGames,
            long totalWins,
            MpStats multiplayer
    ) {}

    public record LeaderboardRow(
            int rank,
            Long userId,
            String username,
            String difficulty,
            String mode,
            Integer bestTimeSeconds,
            Long totalScore,
            Integer totalGames,
            Integer totalWins
    ) {}

    public record MatchResultRequest(
            @NotBlank(message = "Сложность обязательна")
            @Pattern(regexp = "EASY|MEDIUM|HARD", message = "Допустимо EASY, MEDIUM или HARD")
            String difficulty,

            @NotBlank(message = "Режим обязателен")
            @Pattern(regexp = "CLASSIC|TIMED", message = "Допустимо CLASSIC или TIMED")
            String mode,

            @Min(value = 0, message = "Время не может быть отрицательным")
            @Max(value = 86400, message = "Время слишком большое")
            int durationSeconds,

            boolean win
    ) {}

    public record MatchResultResponse(
            boolean saved,
            String difficulty,
            String mode,
            int durationSeconds,
            boolean win,
            Integer bestTimeSeconds,
            Integer rank
    ) {}
}
