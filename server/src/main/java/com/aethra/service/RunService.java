package com.aethra.service;

import com.aethra.dto.CreateHeroRequest;
import com.aethra.dto.RestartResponse;
import com.aethra.dto.RunSummary;
import com.aethra.entity.Hero;
import com.aethra.entity.Run;
import com.aethra.error.ConflictException;
import com.aethra.error.NotFoundException;
import com.aethra.repository.HeroRepository;
import com.aethra.repository.RunRepository;
import java.time.Clock;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The life of a run, measured with the SERVER clock: it starts at the hero's first battle,
 * counts every turn, and finishes exactly once (boss won, boss lost, or restart). The unique
 * constraint runs(hero_id) plus the "already finished" check make a second leaderboard row impossible.
 */
@Service
public class RunService {
    private final RunRepository runs;
    private final HeroRepository heroes;
    private final HeroService heroService;
    private final Clock clock;

    public RunService(RunRepository runs, HeroRepository heroes, HeroService heroService, Clock clock) {
        this.runs = runs; this.heroes = heroes; this.heroService = heroService; this.clock = clock;
    }

    /** Called by every battle turn: starts the run at the first turn, then counts the turn. */
    @Transactional
    public void recordTurn(Hero hero) {
        Run run = runs.findByHeroId(hero.getId()).orElseGet(() -> runs.save(new Run(hero, clock.instant())));
        run.addTurn();
    }

    /** 409 RUN_FINISHED if this hero's run is over: a finished run cannot fight any more. */
    @Transactional(readOnly = true)
    public void requireActive(Long heroId) {
        if (isFinished(heroId))
            throw new ConflictException("RUN_FINISHED", "This run is finished. Restart to play again.");
    }

    @Transactional(readOnly = true)
    public boolean isFinished(Long heroId) {
        return runs.findByHeroId(heroId).map(Run::isFinished).orElse(false);
    }

    @Transactional(readOnly = true)
    public Optional<Run> find(Long heroId) { return runs.findByHeroId(heroId); }

    /** Finishes the run once. A run that is already finished is returned unchanged. */
    @Transactional
    public Run finish(Hero hero, String ending, boolean won) {
        Run run = runs.findByHeroId(hero.getId()).orElseGet(() -> runs.save(new Run(hero, clock.instant())));
        if (!run.isFinished()) run.finish(hero, ending, won, clock.instant());
        return run;
    }

    public static RunSummary summary(Run r) {
        return new RunSummary(r.getHeroName(), r.getHeroClass(), r.getLevel(), r.getFloorReached(), r.getEnding(),
                r.getTotalTurns(), r.getDurationSeconds() == null ? 0 : r.getDurationSeconds(), r.isWon());
    }

    /**
     * Restart: closes the current run if it is still open (ending "Abandoned", no win), then creates a new
     * level-1 hero with the same name, gender and class on floor 1. The old run is never counted twice.
     */
    @Transactional
    public RestartResponse restart(Long heroId) {
        Hero old = heroes.findByIdForUpdate(heroId)
                .orElseThrow(() -> new NotFoundException("HERO_NOT_FOUND", "No hero with id " + heroId));
        runs.findByHeroId(heroId).filter(r -> !r.isFinished())
                .ifPresent(r -> r.finish(old, EndingService.ABANDONED, false, clock.instant()));
        var created = heroService.createHero(new CreateHeroRequest(old.getName(), old.getGender(), old.getHeroClass()));
        return new RestartResponse(created.id());
    }
}
