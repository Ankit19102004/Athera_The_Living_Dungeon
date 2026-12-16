package com.aethra.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aethra.dto.BossBattleResponse;
import com.aethra.engine.EngineResponse;
import com.aethra.entity.BossState;
import com.aethra.entity.ClassDef;
import com.aethra.entity.DungeonFloor;
import com.aethra.entity.EnemyMove;
import com.aethra.entity.Hero;
import com.aethra.entity.HeroPower;
import com.aethra.entity.Power;
import com.aethra.entity.Run;
import com.aethra.error.ConflictException;
import com.aethra.repository.BattleStateRepository;
import com.aethra.repository.BossStateRepository;
import com.aethra.repository.DungeonFloorRepository;
import com.aethra.repository.EnemyMoveRepository;
import com.aethra.repository.HeroPowerRepository;
import com.aethra.repository.HeroRepository;
import com.aethra.support.FakeEngineClient;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests of the boss fight rules: (d) "Lost Crown" when the hero reaches 0 hp, (g) 409 on floor 99,
 * and the one-time phase change seen from the outside. Repositories are mocks, the engine is scripted.
 */
class BossServiceTest {
    final HeroRepository heroes = mock(HeroRepository.class);
    final DungeonFloorRepository floors = mock(DungeonFloorRepository.class);
    final HeroPowerRepository heroPowers = mock(HeroPowerRepository.class);
    final BattleStateRepository battles = mock(BattleStateRepository.class);
    final BossStateRepository bosses = mock(BossStateRepository.class);
    final EnemyMoveRepository moves = mock(EnemyMoveRepository.class);
    final StoryFlagService flags = mock(StoryFlagService.class);
    final RunService runs = mock(RunService.class);
    final FakeEngineClient engine = new FakeEngineClient();
    final Clock clock = Clock.fixed(Instant.parse("2030-01-01T00:00:00Z"), ZoneOffset.UTC);

    BossService service;
    Hero hero;
    BossState boss;
    Run run;

    @BeforeEach
    void setUp() {
        BossPhaseService phases = new BossPhaseService(bosses, flags, clock);
        EndingService endings = new EndingService(flags);
        service = new BossService(heroes, floors, heroPowers, battles, bosses, moves, engine, phases, flags, endings,
                runs, new ProgressionService());

        hero = new Hero("Aria", "female", new ClassDef((short) 1, "Warrior", 100, 10));
        hero.setId(7L);
        hero.setCurrentFloor(100);
        boss = new BossState(7L, 500);

        List<HeroPower> slots = List.of(
                new HeroPower(7L, 1, (short) 1, new Power("Slash", "damage", 7, 0)),
                new HeroPower(7L, 2, (short) 1, new Power("Guard", "guard", 50, 1)),
                new HeroPower(7L, 3, (short) 1, new Power("Power Strike", "damage", 12, 2)),
                new HeroPower(7L, 4, (short) 1, new Power("Whirlwind", "damage", 9, 2)));

        when(heroes.findByIdForUpdate(7L)).thenReturn(Optional.of(hero));
        when(heroes.findById(7L)).thenReturn(Optional.of(hero));
        when(floors.findById(100)).thenReturn(Optional.of(
                new DungeonFloor(100, "boss", "Hollow King", 500, "Dragon Breath", 12, 1000, 1000)));
        when(heroPowers.findByIdHeroIdOrderByIdSlot(7L)).thenReturn(slots);
        when(battles.findById(7L)).thenReturn(Optional.empty());
        when(bosses.findById(7L)).thenReturn(Optional.of(boss));
        when(moves.findByEnemyTypeOrderById("boss")).thenReturn(List.of(
                new EnemyMove("boss", "Dragon Breath", 12, 0, 1, false, true, 2),
                new EnemyMove("boss", "Hollow Gaze", 18, 0, 1, true, true, 1),
                new EnemyMove("boss", "Hollow Storm", 26, 2, 2, false, true, 1)));
        when(flags.flagsOf(7L)).thenReturn(Set.of());
        run = new Run(hero, clock.instant());
        when(runs.finish(any(), anyString(), anyBoolean())).thenAnswer(inv -> {
            run.finish(inv.getArgument(0), inv.getArgument(1), inv.getArgument(2), clock.instant());
            return run;
        });
    }

    @Test
    void bossEndpointsAreRefusedOnFloor99() {                                    // (g)
        hero.setCurrentFloor(99);

        assertThatThrownBy(() -> service.status(7L))
                .isInstanceOf(ConflictException.class).hasMessageContaining("floor 100");
        assertThatThrownBy(() -> service.fight(7L, "Slash"))
                .isInstanceOf(ConflictException.class).hasMessageContaining("floor 99");
        assertThat(engine.calls).isEmpty();
        verify(bosses, never()).save(any());
    }

    @Test
    void heroAtZeroHpLosesWithLostCrown() {                                      // (d)
        hero.setHp(3);
        engine.enqueue(new EngineResponse(7, 0, 3, 480, "Aria slashes Hollow King for 7."))      // hero hit
              .enqueue(new EngineResponse(20, 0, 480, 0, "Hollow King uses Hollow Gaze on Aria for 20."));

        BossBattleResponse r = service.fight(7L, "Slash");

        assertThat(r.status()).isEqualTo("lost");
        assertThat(r.ending()).isEqualTo("Lost Crown");
        assertThat(r.heroHp()).isZero();
        assertThat(r.run().won()).isFalse();
        assertThat(r.run().ending()).isEqualTo("Lost Crown");
        verify(runs).finish(hero, "Lost Crown", false);
    }

    @Test
    void anOngoingTurnRevealsNoEnding() {
        engine.enqueue(new EngineResponse(7, 0, 100, 490, "hit"))
              .enqueue(new EngineResponse(12, 0, 490, 88, "breath"));

        BossBattleResponse r = service.fight(7L, "Slash");

        assertThat(r.status()).isEqualTo("ongoing");
        assertThat(r.ending()).isNull();
        assertThat(r.run()).isNull();
        assertThat(r.bossHpPercent()).isEqualTo(98);                             // 490/500 -> percentage only
        verify(runs, never()).finish(any(), anyString(), anyBoolean());
    }

    @Test
    void crossingFiftyPercentReportsPhaseChangedOnceAndSavesThePhase() {
        boss.setBossHp(260);
        engine.enqueue(new EngineResponse(10, 0, 100, 250, "hit"))               // exactly 50%
              .enqueue(new EngineResponse(26, 0, 250, 74, "storm"));

        BossBattleResponse first = service.fight(7L, "Slash");
        assertThat(first.status()).isEqualTo("phase_changed");
        assertThat(first.phase()).isEqualTo(2);
        assertThat(boss.getPhase()).isEqualTo(2);
        verify(bosses).saveAndFlush(boss);

        engine.enqueue(new EngineResponse(10, 0, 74, 240, "hit"))                // next turn: still phase 2
              .enqueue(new EngineResponse(12, 0, 240, 62, "breath"));
        BossBattleResponse second = service.fight(7L, "Whirlwind");
        assertThat(second.status()).isEqualTo("ongoing");
        assertThat(second.phase()).isEqualTo(2);
        verify(bosses, org.mockito.Mockito.times(1)).saveAndFlush(boss);         // the change was saved exactly once
    }

    @Test
    void phaseTwoBossOpensWithHollowStorm() {
        boss.setBossHp(260);
        engine.enqueue(new EngineResponse(10, 0, 100, 250, "hit"))
              .enqueue(new EngineResponse(26, 0, 250, 74, "storm"));

        BossBattleResponse r = service.fight(7L, "Slash");

        assertThat(r.bossMove()).isEqualTo("Hollow Storm");
        var bossCall = engine.calls.get(1).attacker();
        assertThat(bossCall.power()).isEqualTo("Hollow Storm");
        assertThat(bossCall.powerValue()).isEqualTo(26);                         // the value comes from enemy_moves
    }

    @Test
    void hollowGazeIgnoresTheHeroGuard() {
        // The hero guards; scan turn numbers (= seeds) until the server picks the Gaze, then check the guard is ignored.
        boolean gazeSeen = false;
        for (int turn = 0; turn < 40 && !gazeSeen; turn++) {
            engine.reset();
            BossState b = new BossState(7L, 500);
            when(bosses.findById(7L)).thenReturn(Optional.of(b));
            engine.enqueue(new EngineResponse(0, 0, 100, 500, "guard")).enqueue(new EngineResponse(18, 0, 500, 80, "x"));
            // vary the seed through the turn count by pre-seeding a battle state
            var st = new com.aethra.entity.BattleState(7L);
            st.begin(100, 500);
            st.setTurnCount(turn);
            when(battles.findById(7L)).thenReturn(Optional.of(st));
            BossBattleResponse r = service.fight(7L, "Guard");
            if ("Hollow Gaze".equals(r.bossMove())) {
                gazeSeen = true;
                assertThat(engine.calls.get(1).defender().guarding()).isNull();   // guard NOT passed to the engine
            } else {
                assertThat(engine.calls.get(1).defender().guarding()).isTrue();   // other moves are guarded
            }
        }
        assertThat(gazeSeen).isTrue();
    }

    @Test
    void killingTheBossPaysRewardsAndSetsTheEnding() {
        boss.setBossHp(5);
        when(flags.flagsOf(7L)).thenReturn(Set.of(StoryFlagService.FOUND_LANTERN));
        engine.enqueue(new EngineResponse(9, 0, 100, 0, "Aria slashes Hollow King for 9."));

        BossBattleResponse r = service.fight(7L, "Slash");

        assertThat(r.status()).isEqualTo("won");
        assertThat(r.ending()).isEqualTo("Ember Dawn");
        assertThat(r.bossHpPercent()).isZero();
        assertThat(r.coinsGained()).isEqualTo(1000);
        assertThat(hero.getCoins()).isEqualTo(1000);
        assertThat(r.run().won()).isTrue();
        verify(flags).onBossPhaseOneEnded(hero);                                  // killed straight out of phase 1
    }
}
