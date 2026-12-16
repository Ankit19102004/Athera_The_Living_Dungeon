package com.aethra.service;

import com.aethra.entity.EnemyMove;
import java.util.List;
import java.util.Random;

/**
 * The SERVER (not an AI) decides the boss's move. Rules, no database:
 *  - only moves with min_phase <= current phase exist;
 *  - a move with a cooldown (Hollow Storm) is chosen whenever it is ready;
 *  - otherwise a move without cooldown is picked by weight, using the turn's seed (repeatable).
 */
public final class BossMoveSelector {
    private static final long MOVE_SALT = 0x2545F4914F6CDD1DL;

    private BossMoveSelector() {}

    /** The move with a cooldown that exists in this phase, or null. */
    public static EnemyMove special(List<EnemyMove> moves, int phase) {
        return moves.stream().filter(m -> m.getMinPhase() <= phase && m.getCooldown() > 0).findFirst().orElse(null);
    }

    public static EnemyMove choose(List<EnemyMove> moves, int phase, int specialCooldown, long seed) {
        EnemyMove special = special(moves, phase);
        if (special != null && specialCooldown == 0) return special;

        List<EnemyMove> pool = moves.stream().filter(m -> m.getMinPhase() <= phase && m.getCooldown() == 0).toList();
        int total = pool.stream().mapToInt(EnemyMove::getWeight).sum();
        if (total <= 0) throw new IllegalStateException("The boss has no move it can use in phase " + phase);
        int pick = new Random(SeedMixer.mix(seed ^ MOVE_SALT)).nextInt(total);
        for (EnemyMove m : pool) {
            pick -= m.getWeight();
            if (pick < 0) return m;
        }
        return pool.get(0);
    }

    /** The special move's cooldown after this boss turn: restarted if it was used, otherwise one turn less. */
    public static int nextSpecialCooldown(EnemyMove used, int currentCooldown) {
        return used.getCooldown() > 0 ? used.getCooldown() : Math.max(0, currentCooldown - 1);
    }
}
