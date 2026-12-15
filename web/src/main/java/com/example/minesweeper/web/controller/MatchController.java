package com.example.minesweeper.web.controller;

import com.example.minesweeper.web.dto.ApiDtos;
import com.example.minesweeper.web.security.AuthPrincipal;
import com.example.minesweeper.web.service.MatchService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/matches")
public class MatchController {

    private final MatchService matchService;

    public MatchController(MatchService matchService) {
        this.matchService = matchService;
    }

    @PostMapping("/result")
    public ApiDtos.MatchResultResponse submit(
            @AuthenticationPrincipal AuthPrincipal principal,
            @Valid @RequestBody ApiDtos.MatchResultRequest request) {
        return matchService.saveResult(principal.userId(), request);
    }
}
