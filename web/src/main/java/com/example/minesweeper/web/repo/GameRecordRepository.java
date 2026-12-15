package com.example.minesweeper.web.repo;

import com.example.minesweeper.web.model.GameRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface GameRecordRepository extends JpaRepository<GameRecordEntity, Long> {

    List<GameRecordEntity> findTop50ByUserIdOrderByPlayedAtDesc(Long userId);

    long countByUserId(Long userId);

    long countByUserIdAndWinTrue(Long userId);

    Optional<GameRecordEntity>
    findFirstByUserIdAndDifficultyAndModeAndWinTrueOrderByDurationSecondsAsc(
            Long userId, String difficulty, String mode);

    @Query(value = """
            SELECT difficulty, mode, COUNT(*) AS total_games,
                   SUM(CASE WHEN win THEN 1 ELSE 0 END) AS wins,
                   MIN(CASE WHEN win THEN duration_seconds END) AS best_time
            FROM game_records
            WHERE user_id = :userId
            GROUP BY difficulty, mode
            ORDER BY
                CASE mode WHEN 'CLASSIC' THEN 1 WHEN 'TIMED' THEN 2 ELSE 3 END,
                CASE difficulty WHEN 'EASY' THEN 1 WHEN 'MEDIUM' THEN 2
                                WHEN 'HARD' THEN 3 ELSE 4 END
            """, nativeQuery = true)
    List<Object[]> statsByDifficulty(@Param("userId") long userId);
}
