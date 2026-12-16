package com.aethra.service;

import com.aethra.dto.EndingResponse;
import com.aethra.entity.Run;
import com.aethra.error.ConflictException;
import com.aethra.error.NotFoundException;
import com.aethra.repository.HeroRepository;
import com.aethra.repository.RunRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only questions about a hero's run. The ending is revealed only after the run is finished. */
@Service
public class RunQueryService {
    private final HeroRepository heroes;
    private final RunRepository runs;

    public RunQueryService(HeroRepository heroes, RunRepository runs) { this.heroes = heroes; this.runs = runs; }

    @Transactional(readOnly = true)
    public EndingResponse ending(Long heroId) {
        if (!heroes.existsById(heroId)) throw new NotFoundException("HERO_NOT_FOUND", "No hero with id " + heroId);
        Run run = runs.findByHeroId(heroId).filter(Run::isFinished)
                .orElseThrow(() -> new ConflictException("RUN_NOT_FINISHED", "The run is not finished yet."));
        return new EndingResponse(run.getEnding(), RunService.summary(run));
    }
}
