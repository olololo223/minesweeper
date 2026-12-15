package com.example.minesweeper.web.service;

import com.example.minesweeper.web.dto.ApiDtos;
import com.example.minesweeper.web.model.LeaderboardEntity;
import com.example.minesweeper.web.model.MpLeaderboardEntity;
import com.example.minesweeper.web.model.UserEntity;
import com.example.minesweeper.web.repo.LeaderboardRepository;
import com.example.minesweeper.web.repo.MpLeaderboardRepository;
import com.example.minesweeper.web.repo.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class LeaderboardService {

    private static final Set<String> DIFFICULTIES = Set.of("EASY", "MEDIUM", "HARD");
    private static final Set<String> MODES = Set.of("CLASSIC", "TIMED");

    private final LeaderboardRepository leaderboard;
    private final MpLeaderboardRepository mpLeaderboard;
    private final UserRepository users;

    public LeaderboardService(LeaderboardRepository leaderboard,
                              MpLeaderboardRepository mpLeaderboard,
                              UserRepository users) {
        this.leaderboard = leaderboard;
        this.mpLeaderboard = mpLeaderboard;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<ApiDtos.LeaderboardRow> single(String difficulty,
                                               String mode,
                                               int limit) {
        String diff = normalize(difficulty, DIFFICULTIES, "EASY", "Неизвестная сложность");
        String m = normalize(mode, MODES, "CLASSIC", "Неизвестный режим");
        int size = Math.max(1, Math.min(limit, 100));

        List<LeaderboardEntity> entries =
                leaderboard.findTop100ByDifficultyAndModeOrderByBestTimeSecondsAsc(diff, m);
        if (entries.size() > size) {
            entries = entries.subList(0, size);
        }

        Map<Long, String> names = names(entries.stream()
                .map(LeaderboardEntity::getUserId)
                .collect(Collectors.toSet()));

        List<ApiDtos.LeaderboardRow> rows = new ArrayList<>();
        int rank = 1;
        for (LeaderboardEntity e : entries) {
            rows.add(new ApiDtos.LeaderboardRow(
                    rank++,
                    e.getUserId(),
                    names.getOrDefault(e.getUserId(), "user#" + e.getUserId()),
                    e.getDifficulty(),
                    e.getMode(),
                    e.getBestTimeSeconds(),
                    null, null, null));
        }
        return rows;
    }

    @Transactional(readOnly = true)
    public List<ApiDtos.LeaderboardRow> multiplayer(int limit) {
        int size = Math.max(1, Math.min(limit, 100));
        List<MpLeaderboardEntity> entries = mpLeaderboard.findTop100ByOrderByTotalScoreDesc();
        if (entries.size() > size) {
            entries = entries.subList(0, size);
        }

        Map<Long, String> names = names(entries.stream()
                .map(MpLeaderboardEntity::getUserId)
                .collect(Collectors.toSet()));

        List<ApiDtos.LeaderboardRow> rows = new ArrayList<>();
        int rank = 1;
        for (MpLeaderboardEntity e : entries) {
            rows.add(new ApiDtos.LeaderboardRow(
                    rank++,
                    e.getUserId(),
                    names.getOrDefault(e.getUserId(), "user#" + e.getUserId()),
                    null, null, null,
                    e.getTotalScore(),
                    e.getTotalGames(),
                    e.getTotalWins()));
        }
        return rows;
    }

    private Map<Long, String> names(Set<Long> ids) {
        Map<Long, String> result = new HashMap<>();
        for (UserEntity user : users.findAllById(ids)) {
            result.put(user.getId(), user.getUsername());
        }
        return result;
    }

    private static String normalize(String value,
                                    Set<String> allowed,
                                    String fallback,
                                    String error) {
        if (value == null || value.isBlank()) return fallback;
        String normalized = value.trim().toUpperCase();
        if (!allowed.contains(normalized)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, error);
        }
        return normalized;
    }
}
