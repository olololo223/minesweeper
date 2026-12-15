package com.example.minesweeper.web.service;

import com.example.minesweeper.web.dto.ApiDtos;
import com.example.minesweeper.web.model.GameRecordEntity;
import com.example.minesweeper.web.model.MpLeaderboardEntity;
import com.example.minesweeper.web.model.UserEntity;
import com.example.minesweeper.web.repo.GameRecordRepository;
import com.example.minesweeper.web.repo.MpLeaderboardRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class StatsService {

    private final AuthService authService;
    private final GameRecordRepository records;
    private final MpLeaderboardRepository mpLeaderboard;

    public StatsService(AuthService authService,
                        GameRecordRepository records,
                        MpLeaderboardRepository mpLeaderboard) {
        this.authService = authService;
        this.records = records;
        this.mpLeaderboard = mpLeaderboard;
    }

    @Transactional(readOnly = true)
    public ApiDtos.UserProfileResponse profile(long userId) {
        UserEntity user = authService.requireUser(userId);
        return new ApiDtos.UserProfileResponse(
                authService.summary(user),
                records.countByUserId(userId),
                records.countByUserIdAndWinTrue(userId),
                mpStats(userId));
    }

    @Transactional(readOnly = true)
    public ApiDtos.UserStatsResponse stats(long userId) {
        UserEntity user = authService.requireUser(userId);

        List<ApiDtos.DifficultyStats> byDifficulty = new ArrayList<>();
        Map<String, int[]> byMode = new LinkedHashMap<>();
        byMode.put("CLASSIC", new int[]{0, 0});
        byMode.put("TIMED", new int[]{0, 0});

        for (Object[] row : records.statsByDifficulty(userId)) {
            String difficulty = String.valueOf(row[0]);
            String mode = String.valueOf(row[1]);
            int total = ((Number) row[2]).intValue();
            int wins = row[3] == null ? 0 : ((Number) row[3]).intValue();
            Integer best = row[4] == null ? null : ((Number) row[4]).intValue();

            byDifficulty.add(new ApiDtos.DifficultyStats(
                    difficulty, mode, total, wins, best));

            int[] slot = byMode.computeIfAbsent(mode, key -> new int[]{0, 0});
            slot[0] += total;
            slot[1] += wins;
        }

        List<ApiDtos.ModeTotals> modeTotals = new ArrayList<>();
        for (Map.Entry<String, int[]> e : byMode.entrySet()) {
            modeTotals.add(new ApiDtos.ModeTotals(
                    e.getKey(), e.getValue()[0], e.getValue()[1]));
        }

        List<ApiDtos.RecentGame> recent = records
                .findTop50ByUserIdOrderByPlayedAtDesc(userId)
                .stream()
                .map(this::recentGame)
                .toList();

        return new ApiDtos.UserStatsResponse(
                user.getId(),
                user.getUsername(),
                records.countByUserId(userId),
                records.countByUserIdAndWinTrue(userId),
                byDifficulty,
                recent,
                modeTotals,
                mpStats(userId));
    }

    private ApiDtos.RecentGame recentGame(GameRecordEntity record) {
        return new ApiDtos.RecentGame(
                record.getDifficulty(),
                record.getMode(),
                record.getDurationSeconds(),
                record.isWin(),
                record.getPlayedAt());
    }

    private ApiDtos.MpStats mpStats(long userId) {
        return mpLeaderboard.findByUserId(userId)
                .map(mp -> new ApiDtos.MpStats(
                        mp.getTotalScore(), mp.getTotalGames(), mp.getTotalWins()))
                .orElseGet(() -> new ApiDtos.MpStats(0, 0, 0));
    }
}
