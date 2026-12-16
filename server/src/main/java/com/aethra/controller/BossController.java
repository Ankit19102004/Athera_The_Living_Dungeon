package com.aethra.controller;

import com.aethra.dto.BattleRequest;
import com.aethra.dto.BossBattleResponse;
import com.aethra.dto.BossStatusResponse;
import com.aethra.service.BossService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** HTTP endpoints of the floor-100 boss. Only HTTP here; the rules are in BossService. */
@RestController
@RequestMapping("/api/heroes/{id}/boss")
public class BossController {
    private final BossService bossService;

    public BossController(BossService bossService) { this.bossService = bossService; }

    /** GET /api/heroes/{id}/boss: phase, boss hp in percent, visible moves (409 if not on floor 100). */
    @GetMapping
    public BossStatusResponse status(@PathVariable Long id) { return bossService.status(id); }

    /** POST /api/heroes/{id}/boss/battles: play one turn against the boss. */
    @PostMapping("/battles")
    public BossBattleResponse fight(@PathVariable Long id, @Valid @RequestBody BattleRequest request) {
        return bossService.fight(id, request.power());
    }
}
