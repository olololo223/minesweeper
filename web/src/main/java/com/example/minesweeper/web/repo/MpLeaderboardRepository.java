package com.example.minesweeper.web.repo;

import com.example.minesweeper.web.model.MpLeaderboardEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MpLeaderboardRepository extends JpaRepository<MpLeaderboardEntity, Long> {
    Optional<MpLeaderboardEntity> findByUserId(Long userId);
    List<MpLeaderboardEntity> findTop100ByOrderByTotalScoreDesc();
}
