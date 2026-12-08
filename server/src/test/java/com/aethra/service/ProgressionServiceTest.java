package com.aethra.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.aethra.entity.ClassDef;
import com.aethra.entity.Hero;
import org.junit.jupiter.api.Test;

/** Tests of the xp / level-up rules. */
class ProgressionServiceTest {
    private final ProgressionService progression = new ProgressionService();

    private Hero newHero() { return new Hero("Aria", "female", new ClassDef((short) 1, "Warrior", 60, 10)); }

    @Test
    void notEnoughXpDoesNotLevelUp() {
        Hero h = newHero();
        assertThat(progression.applyXp(h, 99)).isZero();
        assertThat(h.getLevel()).isEqualTo(1);
        assertThat(h.getPendingPowerPicks()).isZero();
    }

    @Test
    void oneLevelUpGivesHpAndOnePowerToLearn() {
        Hero h = newHero();
        h.setHp(50);
        assertThat(progression.applyXp(h, 100)).isEqualTo(1);
        assertThat(h.getLevel()).isEqualTo(2);
        assertThat(h.getXp()).isZero();
        assertThat(h.getMaxHp()).isEqualTo(70);
        assertThat(h.getHp()).isEqualTo(60);
        assertThat(h.getPendingPowerPicks()).isEqualTo(1);
    }

    @Test
    void bigXpGainsGiveSeveralLevels() {
        Hero h = newHero();
        assertThat(progression.applyXp(h, 100 + 200 + 50)).isEqualTo(2);   // 100 for lvl 2, 200 for lvl 3
        assertThat(h.getLevel()).isEqualTo(3);
        assertThat(h.getXp()).isEqualTo(50);
        assertThat(h.getPendingPowerPicks()).isEqualTo(2);
    }
}
