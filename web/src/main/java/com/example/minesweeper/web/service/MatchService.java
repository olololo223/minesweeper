package com.example.minesweeper.web.service;

import com.example.minesweeper.web.dto.ApiDtos;
import com.example.minesweeper.web.model.GameRecordEntity;
import com.example.minesweeper.web.model.LeaderboardEntity;
import com.example.minesweeper.web.repo.GameRecordRepository;
import com.example.minesweeper.web.repo.LeaderboardRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MatchService {

    private final GameRecordRepository records;
    private final LeaderboardRepository leaderboard;

    public MatchService(GameRecordRepository records,
                        LeaderboardRepository leaderboard) {
        this.records = records;
        this.leaderboard = leaderboard;
    }

    @Transactional
    public ApiDtos.MatchResultResponse saveResult(long userId,
                                                  ApiDtos.MatchResultRequest request) {
        GameRecordEntity record = new GameRecordEntity();
        record.setUserId(userId);
        record.setDifficulty(request.difficulty());
        record.setMode(request.mode());
        record.setDurationSeconds(request.durationSeconds());
        record.setWin(request.win());
        records.save(record);

        Integer bestTime = null;
        Integer rank = null;

        if (request.win()) {
            LeaderboardEntity entry = leaderboard
                    .findByUserIdAndDifficultyAndMode(
                            userId, request.difficulty(), request.mode())
                    .orElse(null);

            if (entry == null) {
                entry = new LeaderboardEntity();
                entry.setUserId(userId);
                entry.setDifficulty(request.difficulty());
                entry.setMode(request.mode());
                entry.setBestTimeSeconds(request.durationSeconds());
                leaderboard.save(entry);
            } else if (request.durationSeconds() < entry.getBestTimeSeconds()) {
                entry.setBestTimeSeconds(request.durationSeconds());
                leaderboard.save(entry);
            }

            bestTime = entry.getBestTimeSeconds();
            rank = (int) leaderboard
                    .countByDifficultyAndModeAndBestTimeSecondsLessThan(
                            request.difficulty(), request.mode(), bestTime) + 1;
        }

        return new ApiDtos.MatchResultResponse(
                true,
                request.difficulty(),
                request.mode(),
                request.durationSeconds(),
                request.win(),
                bestTime,
                rank);
    }
}
