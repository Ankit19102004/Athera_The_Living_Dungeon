package com.aethra.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

/** Unit tests (c): endings are checked in order Ember Dawn, Quiet Crown, Hollow Victor; Lost Crown on defeat. */
class EndingServiceTest {
    static final String LANTERN = StoryFlagService.FOUND_LANTERN;
    static final String SPARED = StoryFlagService.SPARED_GUARD;

    @Test
    void bothFlagsGiveEmberDawn() {
        assertThat(EndingService.decide(true, Set.of(LANTERN, SPARED))).isEqualTo("Ember Dawn");
    }

    @Test
    void lanternAloneGivesEmberDawn() {
        assertThat(EndingService.decide(true, Set.of(LANTERN))).isEqualTo("Ember Dawn");
    }

    @Test
    void sparedGuardAloneGivesQuietCrown() {
        assertThat(EndingService.decide(true, Set.of(SPARED))).isEqualTo("Quiet Crown");
    }

    @Test
    void noFlagsGiveHollowVictor() {
        assertThat(EndingService.decide(true, Set.of())).isEqualTo("Hollow Victor");
        assertThat(EndingService.decide(true, Set.of(StoryFlagService.WOUNDED_HOLLOW))).isEqualTo("Hollow Victor");
    }

    @Test
    void defeatIsAlwaysLostCrownWhateverTheFlags() {
        assertThat(EndingService.decide(false, Set.of(LANTERN, SPARED))).isEqualTo("Lost Crown");
        assertThat(EndingService.decide(false, Set.of())).isEqualTo("Lost Crown");
    }

    @Test
    void onlyTheThreeBossEndingsWin() {
        assertThat(EndingService.isWin("Ember Dawn")).isTrue();
        assertThat(EndingService.isWin("Quiet Crown")).isTrue();
        assertThat(EndingService.isWin("Hollow Victor")).isTrue();
        assertThat(EndingService.isWin("Lost Crown")).isFalse();
        assertThat(EndingService.isWin("Abandoned")).isFalse();
    }
}
