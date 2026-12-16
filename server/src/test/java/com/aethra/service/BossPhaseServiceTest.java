package com.aethra.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.aethra.entity.BossState;
import com.aethra.entity.ClassDef;
import com.aethra.entity.Hero;
import com.aethra.repository.BossStateRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/** Unit tests (a): phase 2 starts at exactly 50% boss hp, and only once. */
class BossPhaseServiceTest {
    final BossStateRepository bosses = mock(BossStateRepository.class);
    final StoryFlagService flags = mock(StoryFlagService.class);
    final Clock clock = Clock.fixed(Instant.parse("2030-01-01T00:00:00Z"), ZoneOffset.UTC);
    final BossPhaseService phases = new BossPhaseService(bosses, flags, clock);
    final Hero hero = new Hero("Aria", "female", new ClassDef((short) 1, "Warrior", 60, 10));

    private BossState bossAt(int hp) {
        BossState b = new BossState(7L, 500);
        b.setBossHp(hp);
        return b;
    }

    @Test
    void ruleIsExactlyFiftyPercentOrLess() {
        assertThat(BossPhaseService.shouldEnterPhase2(1, 251, 500)).isFalse();   // 50.2%
        assertThat(BossPhaseService.shouldEnterPhase2(1, 250, 500)).isTrue();    // exactly 50%
        assertThat(BossPhaseService.shouldEnterPhase2(1, 1, 500)).isTrue();
        assertThat(BossPhaseService.shouldEnterPhase2(1, 0, 500)).isFalse();     // a dead boss has no phase 2
    }

    @Test
    void phaseTwoStartsAtExactlyHalfHp() {
        BossState boss = bossAt(250);

        assertThat(phases.advanceIfNeeded(boss, hero)).isTrue();

        assertThat(boss.getPhase()).isEqualTo(2);
        assertThat(boss.getPhaseChangedAt()).isEqualTo(clock.instant());
        verify(bosses).saveAndFlush(boss);                    // saved before the turn is answered
        verify(flags).onBossPhaseOneEnded(hero);
    }

    @Test
    void justAboveHalfStaysInPhaseOne() {
        BossState boss = bossAt(251);
        assertThat(phases.advanceIfNeeded(boss, hero)).isFalse();
        assertThat(boss.getPhase()).isEqualTo(1);
        assertThat(boss.getPhaseChangedAt()).isNull();
    }

    @Test
    void phaseTwoStartsOnlyOnce() {
        BossState boss = bossAt(250);
        assertThat(phases.advanceIfNeeded(boss, hero)).isTrue();
        Instant first = boss.getPhaseChangedAt();

        boss.setBossHp(100);                                  // later turns, boss weaker still
        assertThat(phases.advanceIfNeeded(boss, hero)).isFalse();
        assertThat(boss.getPhaseChangedAt()).isEqualTo(first);
        verify(bosses, times(1)).saveAndFlush(boss);          // never saved as a "change" again
        verify(flags, times(1)).onBossPhaseOneEnded(hero);
    }
}
