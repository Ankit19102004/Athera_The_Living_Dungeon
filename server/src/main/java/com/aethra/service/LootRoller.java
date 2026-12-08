package com.aethra.service;

import com.aethra.entity.Item;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * Pure loot rules, no database: the same floor, seed and candidate list always give the same result.
 *  - Drop chance rises linearly with the floor: 10% on floor 1 up to 40% on floor 100.
 *  - If it drops, the item is picked among the candidates by their drop weights (items.drop_chance).
 */
public final class LootRoller {
    private static final long LOOT_SALT = 0x5DEECE66DL;      // keeps the loot roll apart from the battle's own rolls

    private LootRoller() {}

    /** Drop chance in basis points (1000 = 10%): 1000 on floor 1 ... 4000 on floor 100. */
    public static int chanceBasisPoints(int floor) {
        int f = Math.max(1, Math.min(100, floor));
        return 1000 + (3000 * (f - 1)) / 99;
    }

    /**
     * Rolls the loot of a won fight.
     * @param candidates items that may drop on this floor, in a stable order (by id)
     * @return the dropped item, or empty if nothing dropped
     */
    public static Optional<Item> roll(int floor, long seed, List<Item> candidates) {
        Random rnd = SeedMixer.random(seed ^ LOOT_SALT);
        boolean drops = rnd.nextInt(10_000) < chanceBasisPoints(floor);      // always consume the same draws
        int total = 0;
        for (Item i : candidates) total += weight(i);
        if (!drops || total <= 0) return Optional.empty();

        int pick = rnd.nextInt(total);
        for (Item i : candidates) {
            pick -= weight(i);
            if (pick < 0) return Optional.of(i);
        }
        return Optional.empty();
    }

    private static int weight(Item i) {
        return i.getDropChance() == null ? 0 : Math.max(0, i.getDropChance().movePointRight(4).intValue());
    }
}
