package com.example.minesweeper.web.controller;

import com.example.minesweeper.web.dto.ApiDtos;
import com.example.minesweeper.web.service.LeaderboardService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/leaderboard")
public class LeaderboardController {

    private final LeaderboardService leaderboardService;

    public LeaderboardController(LeaderboardService leaderboardService) {
        this.leaderboardService = leaderboardService;
    }

    @GetMapping
    public List<ApiDtos.LeaderboardRow> leaderboard(
            @RequestParam(defaultValue = "EASY") String difficulty,
            @RequestParam(defaultValue = "CLASSIC") String mode,
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(defaultValue = "single") String type) {
        if ("mp".equalsIgnoreCase(type) || "multiplayer".equalsIgnoreCase(type)) {
            return leaderboardService.multiplayer(limit);
        }
        return leaderboardService.single(difficulty, mode, limit);
    }
}
