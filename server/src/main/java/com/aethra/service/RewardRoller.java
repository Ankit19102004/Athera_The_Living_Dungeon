package com.aethra.service;

import com.aethra.entity.RewardTableEntry;
import java.util.List;
import java.util.Optional;

/** Pure weighted pick from the random-reward table: same seed and table, same reward. */
public final class RewardRoller {
    private RewardRoller() {}

    public static Optional<RewardTableEntry> pick(List<RewardTableEntry> table, long seed) {
        int total = 0;
        for (RewardTableEntry e : table) total += Math.max(0, e.getWeight());
        if (total <= 0) return Optional.empty();
        int pick = SeedMixer.random(seed).nextInt(total);
        for (RewardTableEntry e : table) {
            pick -= Math.max(0, e.getWeight());
            if (pick < 0) return Optional.of(e);
        }
        return Optional.empty();
    }
}
