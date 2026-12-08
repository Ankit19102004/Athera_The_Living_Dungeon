package com.aethra.controller;

import com.aethra.dto.BattleRequest;
import com.aethra.dto.BattleResponse;
import com.aethra.service.BattleService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** HTTP endpoint for fighting. Only HTTP here; the rules are in BattleService. */
@RestController
@RequestMapping("/api/heroes/{id}/battles")
public class BattleController {
    private final BattleService battleService;

    public BattleController(BattleService battleService) { this.battleService = battleService; }

    /** POST /api/heroes/{id}/battles: play one turn with the chosen power. */
    @PostMapping
    public BattleResponse fight(@PathVariable Long id, @Valid @RequestBody BattleRequest request) {
        return battleService.fight(id, request.power());
    }
}
