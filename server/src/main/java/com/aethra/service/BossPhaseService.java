package com.aethra.service;

import com.aethra.entity.BossState;
import com.aethra.entity.Hero;
import com.aethra.repository.BossStateRepository;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Boss phase logic. Phase 1 lasts while the boss has more than 50% hp. Phase 2 starts exactly
 * once, when its hp drops to 50% or less; the change is saved (boss_state.phase) and flushed
 * BEFORE the turn is answered, so a reload or a repeated request never repeats it.
 */
@Service
public class BossPhaseService {
    private final BossStateRepository bosses;
    private final StoryFlagService flags;
    private final Clock clock;

    public BossPhaseService(BossStateRepository bosses, StoryFlagService flags, Clock clock) {
        this.bosses = bosses; this.flags = flags; this.clock = clock;
    }

    /** Pure rule: phase 2 starts when we are still in phase 1, the boss lives and hp * 2 <= max hp. */
    public static boolean shouldEnterPhase2(int phase, int bossHp, int bossMaxHp) {
        return phase == 1 && bossHp > 0 && bossHp * 2 <= bossMaxHp;
    }

    /**
     * Starts phase 2 if the rule says so (and sets wounded_hollow if the hero is below 25% hp).
     * @return true only on the turn where the phase actually changed
     */
    @Transactional
    public boolean advanceIfNeeded(BossState boss, Hero hero) {
        if (!shouldEnterPhase2(boss.getPhase(), boss.getBossHp(), boss.getBossMaxHp())) return false;
        if (!boss.enterPhase2(clock.instant())) return false;
        bosses.saveAndFlush(boss);                       // saved before the response is built
        flags.onBossPhaseOneEnded(hero);
        return true;
    }
}
