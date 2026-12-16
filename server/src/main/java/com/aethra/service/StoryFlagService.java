package com.aethra.service;

import com.aethra.entity.Hero;
import com.aethra.entity.Item;
import com.aethra.entity.StoryFlag;
import com.aethra.entity.StoryFlagId;
import com.aethra.repository.StoryFlagDefRepository;
import com.aethra.repository.StoryFlagRepository;
import java.time.Clock;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Story flag logic: WHEN a flag is earned (pure rules) and storing it (table story_flags).
 * Only the server sets flags, always inside the transaction of the turn that earned them,
 * and setting a flag twice is harmless. Flags are never exposed by the API.
 *  - spared_guard   : won the floor-25 fight using only guard powers, without defeating the guard
 *  - found_lantern  : the Ember Lantern dropped as loot
 *  - wounded_hollow : the boss lost phase 1 while the hero had less than 25% hp
 */
@Service
public class StoryFlagService {
    public static final String SPARED_GUARD = "spared_guard";
    public static final String FOUND_LANTERN = "found_lantern";
    public static final String WOUNDED_HOLLOW = "wounded_hollow";
    public static final String EMBER_LANTERN = "Ember Lantern";
    /** The floor with the guard fight. */
    public static final int GUARD_FLOOR = 25;
    /** Guard-power turns in a row (every turn of the fight) after which the guard lets the hero pass. */
    public static final int SPARE_TURNS = 2;

    private final StoryFlagRepository flags;
    private final StoryFlagDefRepository defs;
    private final Clock clock;

    public StoryFlagService(StoryFlagRepository flags, StoryFlagDefRepository defs, Clock clock) {
        this.flags = flags; this.defs = defs; this.clock = clock;
    }

    // ---- pure rules (no database) -------------------------------------------------------

    /** True when a fight on `floor` has used ONLY guard powers for at least SPARE_TURNS turns. */
    public static boolean guardRuleMet(int floor, boolean guardOnly, int guardStreak) {
        return floor == GUARD_FLOOR && guardOnly && guardStreak >= SPARE_TURNS;
    }

    /** True when the hero has less than 25% of its max hp. */
    public static boolean isWounded(int heroHp, int heroMaxHp) {
        return heroHp * 4 < heroMaxHp;
    }

    // ---- rules that set flags -----------------------------------------------------------

    /**
     * Called when ANY fight ends (won or lost). spared_guard is set only for a win on floor 25
     * where the guard was NOT defeated and the guard-only rule was met.
     */
    @Transactional
    public void onFightEnded(Hero hero, int floor, boolean heroWon, boolean enemyDefeated,
                             boolean guardOnly, int guardStreak) {
        if (heroWon && !enemyDefeated && guardRuleMet(floor, guardOnly, guardStreak))
            grant(hero.getId(), SPARED_GUARD);
    }

    /** Called with the loot of a won fight: picking up the Ember Lantern sets found_lantern. */
    @Transactional
    public void onLoot(Hero hero, Optional<Item> drop) {
        drop.filter(i -> EMBER_LANTERN.equalsIgnoreCase(i.getName())).ifPresent(i -> grant(hero.getId(), FOUND_LANTERN));
    }

    /** Called when the boss loses phase 1: a hero below 25% hp at that moment is "wounded". */
    @Transactional
    public void onBossPhaseOneEnded(Hero hero) {
        if (isWounded(hero.getHp(), hero.getMaxHp())) grant(hero.getId(), WOUNDED_HOLLOW);
    }

    // ---- storage ------------------------------------------------------------------------

    /** Sets a flag once. Returns false if the hero already had it. Unknown flag names are a bug. */
    @Transactional
    public boolean grant(Long heroId, String flag) {
        if (!defs.existsById(flag)) throw new IllegalStateException("Unknown story flag: " + flag);
        StoryFlagId id = new StoryFlagId(heroId, flag);
        if (flags.existsById(id)) return false;
        flags.save(new StoryFlag(heroId, flag, clock.instant()));
        return true;
    }

    @Transactional(readOnly = true)
    public Set<String> flagsOf(Long heroId) {
        return new HashSet<>(flags.findFlagKeys(heroId));
    }
}
