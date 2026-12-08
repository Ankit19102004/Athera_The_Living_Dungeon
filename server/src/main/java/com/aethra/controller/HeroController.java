package com.aethra.controller;

import com.aethra.dto.CreateHeroRequest;
import com.aethra.dto.FloorResponse;
import com.aethra.dto.HeroResponse;
import com.aethra.dto.LearnPowerRequest;
import com.aethra.service.HeroService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** HTTP endpoints for heroes. Only HTTP here; the rules are in HeroService. */
@RestController
@RequestMapping("/api/heroes")
public class HeroController {
    private final HeroService heroService;

    public HeroController(HeroService heroService) { this.heroService = heroService; }

    /** POST /api/heroes: create a hero (201). */
    @PostMapping
    public ResponseEntity<HeroResponse> create(@Valid @RequestBody CreateHeroRequest request) {
        HeroResponse hero = heroService.createHero(request);
        return ResponseEntity.created(URI.create("/api/heroes/" + hero.id())).body(hero);
    }

    /** GET /api/heroes/{id}: the hero with its 4 active powers. */
    @GetMapping("/{id}")
    public HeroResponse get(@PathVariable Long id) { return heroService.getHero(id); }

    /** GET /api/heroes/{id}/floor: current floor and enemy type. */
    @GetMapping("/{id}/floor")
    public FloorResponse floor(@PathVariable Long id) { return heroService.getFloor(id); }

    /** POST /api/heroes/{id}/powers: learn a new power after a level-up, forgetting one slot. */
    @PostMapping("/{id}/powers")
    public HeroResponse learnPower(@PathVariable Long id, @Valid @RequestBody LearnPowerRequest request) {
        return heroService.learnPower(id, request);
    }
}
