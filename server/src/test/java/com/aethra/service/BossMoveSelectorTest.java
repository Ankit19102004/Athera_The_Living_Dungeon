package com.aethra.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.aethra.entity.EnemyMove;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The server picks the boss move: Hollow Storm only in phase 2 and only when its cooldown is ready. */
class BossMoveSelectorTest {
    final EnemyMove breath = new EnemyMove("boss", "Dragon Breath", 12, 0, 1, false, true, 2);
    final EnemyMove gaze = new EnemyMove("boss", "Hollow Gaze", 18, 0, 1, true, true, 1);
    final EnemyMove storm = new EnemyMove("boss", "Hollow Storm", 26, 2, 2, false, true, 1);
    final List<EnemyMove> all = List.of(breath, gaze, storm);

    @Test
    void phaseOneNeverUsesTheStorm() {
        Set<String> seen = new HashSet<>();
        for (long seed = 0; seed < 200; seed++) seen.add(BossMoveSelector.choose(all, 1, 0, seed).getName());
        assertThat(seen).containsExactlyInAnyOrder("Dragon Breath", "Hollow Gaze");
    }

    @Test
    void phaseTwoUsesTheStormWhenReady() {
        assertThat(BossMoveSelector.choose(all, 2, 0, 5).getName()).isEqualTo("Hollow Storm");
    }

    @Test
    void phaseTwoFallsBackToTheNormalMovesWhileTheStormCools() {
        for (long seed = 0; seed < 50; seed++)
            assertThat(BossMoveSelector.choose(all, 2, 1, seed).getName()).isNotEqualTo("Hollow Storm");
    }

    @Test
    void stormCooldownGivesOneStormEveryThirdTurn() {
        int cd = 0;
        StringBuilder sequence = new StringBuilder();
        for (int turn = 1; turn <= 9; turn++) {
            EnemyMove m = BossMoveSelector.choose(all, 2, cd, turn);
            sequence.append(m == storm ? 'S' : '.');
            cd = BossMoveSelector.nextSpecialCooldown(m, cd);
        }
        assertThat(sequence.toString()).isEqualTo("S..S..S..");
    }

    @Test
    void sameSeedSameMove() {
        assertThat(BossMoveSelector.choose(all, 1, 0, 99)).isSameAs(BossMoveSelector.choose(all, 1, 0, 99));
    }
}
