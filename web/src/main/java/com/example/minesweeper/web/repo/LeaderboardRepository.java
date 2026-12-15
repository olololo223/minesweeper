package com.example.minesweeper.web.repo;

import com.example.minesweeper.web.model.LeaderboardEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LeaderboardRepository extends JpaRepository<LeaderboardEntity, Long> {

    Optional<LeaderboardEntity> findByUserIdAndDifficultyAndMode(
            Long userId, String difficulty, String mode);

    List<LeaderboardEntity> findTop100ByDifficultyAndModeOrderByBestTimeSecondsAsc(
            String difficulty, String mode);

    long countByDifficultyAndModeAndBestTimeSecondsLessThan(
            String difficulty, String mode, int bestTimeSeconds);
}
