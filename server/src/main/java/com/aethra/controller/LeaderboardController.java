package com.aethra.controller;

import com.aethra.dto.LeaderboardEntry;
import com.aethra.service.LeaderboardService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** HTTP endpoints of the leaderboard (finished runs only). */
@RestController
@RequestMapping("/api/leaderboard")
public class LeaderboardController {
    private final LeaderboardService leaderboard;

    public LeaderboardController(LeaderboardService leaderboard) { this.leaderboard = leaderboard; }

    /** GET /api/leaderboard?limit=10 (default 10, max 50). */
    @GetMapping
    public List<LeaderboardEntry> top(@RequestParam(defaultValue = "10") int limit) { return leaderboard.top(limit); }

    /** GET /api/leaderboard/me?heroId=... : the hero's own run and rank (404 if it has none). */
    @GetMapping("/me")
    public LeaderboardEntry mine(@RequestParam Long heroId) { return leaderboard.mine(heroId); }
}
