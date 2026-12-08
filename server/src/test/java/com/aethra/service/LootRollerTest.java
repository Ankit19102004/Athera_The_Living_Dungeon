package com.aethra.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.aethra.entity.Item;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Tests of the pure loot rules: repeatable rolls, the floor-based chance and the weighted pick. */
class LootRollerTest {
    private static Item item(int id, String name, String weight) {
        Item i = new Item(name, "potion", 25, "heal_hp", 30, new BigDecimal(weight), 1, false);
        i.setId(id);
        return i;
    }

    private final List<Item> candidates = List.of(item(1, "Common", "0.2000"), item(2, "Uncommon", "0.0500"), item(3, "Rare", "0.0100"));

    @Test
    void theSameSeedGivesTheSameLootRoll() {
        for (long seed = 0; seed < 500; seed++) {
            Optional<Item> a = LootRoller.roll(50, seed, candidates);
            Optional<Item> b = LootRoller.roll(50, seed, candidates);
            assertThat(a.map(Item::getName)).isEqualTo(b.map(Item::getName));
        }
    }

    @Test
    void differentSeedsGiveBothDropsAndNoDrops() {
        long drops = 0;
        for (long seed = 0; seed < 200; seed++) if (LootRoller.roll(50, seed, candidates).isPresent()) drops++;
        assertThat(drops).isBetween(1L, 199L);
    }

    @Test
    void theChanceRisesFromTenPercentOnFloorOneToFortyOnFloorOneHundred() {
        assertThat(LootRoller.chanceBasisPoints(1)).isEqualTo(1000);
        assertThat(LootRoller.chanceBasisPoints(100)).isEqualTo(4000);
        int previous = 0;
        for (int floor = 1; floor <= 100; floor++) {
            int chance = LootRoller.chanceBasisPoints(floor);
            assertThat(chance).isGreaterThanOrEqualTo(previous);
            previous = chance;
        }
        assertThat(LootRoller.chanceBasisPoints(50)).isBetween(2400, 2600);
    }

    @Test
    void dropsAreNotStreakyForConsecutiveBattleSeeds() {
        // battle seeds are hero*1e6 + turn*2: consecutive turns must not give correlated rolls
        int longestDryRun = 0, run = 0, drops = 0;
        for (int turn = 1; turn <= 2000; turn++) {
            boolean dropped = LootRoller.roll(1, 7_000_000L + turn * 2L, candidates).isPresent();
            if (dropped) { drops++; run = 0; } else longestDryRun = Math.max(longestDryRun, ++run);
        }
        assertThat(drops).isBetween(160, 240);               // about 10 % of 2000
        assertThat(longestDryRun).isLessThan(80);            // a streaky generator leaves long gaps
    }

    @Test
    void theObservedDropRateFollowsTheFloorChance() {
        assertThat(rate(1)).isBetween(0.08, 0.12);          // about 10 %
        assertThat(rate(100)).isBetween(0.37, 0.43);        // about 40 %
        assertThat(rate(100)).isGreaterThan(rate(1));
    }

    @Test
    void heavierItemsDropMoreOften() {
        int common = 0, rare = 0;
        for (long seed = 0; seed < 30_000; seed++) {
            Optional<Item> drop = LootRoller.roll(100, seed, candidates);
            if (drop.isPresent() && drop.get().getName().equals("Common")) common++;
            if (drop.isPresent() && drop.get().getName().equals("Rare")) rare++;
        }
        assertThat(common).isGreaterThan(rare * 5);
        assertThat(rare).isGreaterThan(0);
    }

    @Test
    void nothingDropsWithoutCandidates() {
        for (long seed = 0; seed < 100; seed++) assertThat(LootRoller.roll(100, seed, List.of())).isEmpty();
    }

    @Test
    void anItemWithZeroWeightNeverDrops() {
        List<Item> list = new ArrayList<>(List.of(item(1, "Never", "0.0000"), item(2, "Always", "0.0100")));
        for (long seed = 0; seed < 2_000; seed++)
            LootRoller.roll(100, seed, list).ifPresent(i -> assertThat(i.getName()).isEqualTo("Always"));
    }

    private double rate(int floor) {
        int n = 20_000, drops = 0;
        for (long seed = 0; seed < n; seed++) if (LootRoller.roll(floor, seed, candidates).isPresent()) drops++;
        return drops / (double) n;
    }
}
