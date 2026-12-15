package com.example.minesweeper.web.controller;

import com.example.minesweeper.web.dto.ApiDtos;
import com.example.minesweeper.web.security.AuthPrincipal;
import com.example.minesweeper.web.service.StatsService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/users")
public class UserController {

    private final StatsService statsService;

    public UserController(StatsService statsService) {
        this.statsService = statsService;
    }

    @GetMapping("/me")
    public ApiDtos.UserProfileResponse me(
            @AuthenticationPrincipal AuthPrincipal principal) {
        return statsService.profile(principal.userId());
    }

    @GetMapping("/{id}/stats")
    public ApiDtos.UserStatsResponse stats(@PathVariable long id) {
        return statsService.stats(id);
    }
}
