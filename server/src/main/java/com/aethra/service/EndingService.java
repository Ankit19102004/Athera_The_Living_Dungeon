package com.aethra.service;

import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * Ending logic. Checked once, when the boss fight is over, in this order:
 *  1. "Ember Dawn"    boss defeated + found_lantern
 *  2. "Quiet Crown"   boss defeated + spared_guard
 *  3. "Hollow Victor" boss defeated (default)
 *  4. "Lost Crown"    the hero's hp reached 0 against the boss (no winning ending)
 * Also knows the one non-boss ending, "Abandoned" (run restarted before it was finished).
 */
@Service
public class EndingService {
    public static final String EMBER_DAWN = "Ember Dawn";
    public static final String QUIET_CROWN = "Quiet Crown";
    public static final String HOLLOW_VICTOR = "Hollow Victor";
    public static final String LOST_CROWN = "Lost Crown";
    public static final String ABANDONED = "Abandoned";

    private final StoryFlagService flags;

    public EndingService(StoryFlagService flags) { this.flags = flags; }

    /** The ending of a finished boss fight for this hero. */
    public String endingFor(Long heroId, boolean bossDefeated) {
        return decide(bossDefeated, bossDefeated ? flags.flagsOf(heroId) : Set.of());
    }

    /** Pure ending rule: the flags matter only when the boss was defeated. */
    public static String decide(boolean bossDefeated, Set<String> heroFlags) {
        if (!bossDefeated) return LOST_CROWN;
        if (heroFlags.contains(StoryFlagService.FOUND_LANTERN)) return EMBER_DAWN;
        if (heroFlags.contains(StoryFlagService.SPARED_GUARD)) return QUIET_CROWN;
        return HOLLOW_VICTOR;
    }

    /** True for the three endings that win the game. */
    public static boolean isWin(String ending) {
        return EMBER_DAWN.equals(ending) || QUIET_CROWN.equals(ending) || HOLLOW_VICTOR.equals(ending);
    }
}
