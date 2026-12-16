package com.aethra.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aethra.entity.ClassDef;
import com.aethra.entity.Hero;
import com.aethra.entity.Item;
import com.aethra.entity.StoryFlag;
import com.aethra.repository.StoryFlagDefRepository;
import com.aethra.repository.StoryFlagRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** Unit tests (b): spared_guard only when the guard-only rule is met; plus the lantern and wounded flags. */
class StoryFlagServiceTest {
    final StoryFlagRepository repo = mock(StoryFlagRepository.class);
    final StoryFlagDefRepository defs = mock(StoryFlagDefRepository.class);
    final StoryFlagService service = new StoryFlagService(repo, defs,
            Clock.fixed(Instant.parse("2030-01-01T00:00:00Z"), ZoneOffset.UTC));
    Hero hero;

    @BeforeEach
    void setUp() {
        hero = new Hero("Aria", "female", new ClassDef((short) 1, "Warrior", 100, 10));
        hero.setId(7L);
        when(defs.existsById(any())).thenReturn(true);
    }

    private static Item item(String name) {
        return new Item(name, "armor", 0, "max_hp_bonus", 5, BigDecimal.ZERO, 1, false);
    }

    private String savedFlag() {
        ArgumentCaptor<StoryFlag> c = ArgumentCaptor.forClass(StoryFlag.class);
        verify(repo).save(c.capture());
        return c.getValue().getId().getFlagKey();
    }

    @Test
    void guardRuleNeedsFloor25GuardOnlyAndEnoughTurns() {
        assertThat(StoryFlagService.guardRuleMet(25, true, 2)).isTrue();
        assertThat(StoryFlagService.guardRuleMet(25, true, 1)).isFalse();     // not enough guard turns
        assertThat(StoryFlagService.guardRuleMet(25, false, 5)).isFalse();    // a non-guard power was used
        assertThat(StoryFlagService.guardRuleMet(24, true, 5)).isFalse();     // wrong floor
    }

    @Test
    void sparedGuardIsSetWhenTheRuleIsMetAndTheGuardSurvives() {
        service.onFightEnded(hero, 25, true, false, true, 2);
        assertThat(savedFlag()).isEqualTo("spared_guard");
    }

    @Test
    void sparedGuardIsNotSetWhenTheGuardWasDefeated() {
        service.onFightEnded(hero, 25, true, true, true, 2);
        verify(repo, never()).save(any());
    }

    @Test
    void sparedGuardIsNotSetAfterAGuardOnlyBreakOrALoss() {
        service.onFightEnded(hero, 25, true, false, false, 4);   // used a damage power once
        service.onFightEnded(hero, 25, false, false, true, 4);   // lost the fight
        service.onFightEnded(hero, 30, true, false, true, 4);    // another floor
        verify(repo, never()).save(any());
    }

    @Test
    void lanternDropSetsFoundLantern() {
        service.onLoot(hero, Optional.of(item("Ember Lantern")));
        assertThat(savedFlag()).isEqualTo("found_lantern");
    }

    @Test
    void otherDropsAndNoDropsSetNothing() {
        service.onLoot(hero, Optional.of(item("Health Potion")));
        service.onLoot(hero, Optional.empty());
        verify(repo, never()).save(any());
    }

    @Test
    void woundedHollowNeedsLessThanTwentyFivePercentHp() {
        hero.setHp(24);                                       // 24 of 100: wounded
        service.onBossPhaseOneEnded(hero);
        assertThat(savedFlag()).isEqualTo("wounded_hollow");
    }

    @Test
    void exactlyTwentyFivePercentIsNotWounded() {
        hero.setHp(25);
        service.onBossPhaseOneEnded(hero);
        verify(repo, never()).save(any());
    }

    @Test
    void aFlagIsStoredOnlyOnceAndUnknownFlagsAreRefused() {
        when(repo.existsById(any())).thenReturn(true);
        assertThat(service.grant(7L, "found_lantern")).isFalse();
        verify(repo, never()).save(any());

        when(defs.existsById("nonsense")).thenReturn(false);
        assertThatThrownBy(() -> service.grant(7L, "nonsense")).isInstanceOf(IllegalStateException.class);
    }
}
