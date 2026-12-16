package com.aethra.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aethra.dto.BattleResponse;
import com.aethra.dto.QuestUpdateView;
import com.aethra.engine.EngineResponse;
import com.aethra.entity.BattleState;
import com.aethra.entity.ClassDef;
import com.aethra.entity.DungeonFloor;
import com.aethra.entity.Hero;
import com.aethra.entity.HeroPower;
import com.aethra.entity.Item;
import com.aethra.entity.Power;
import com.aethra.error.BadRequestException;
import com.aethra.error.ConflictException;
import com.aethra.repository.BattleStateRepository;
import com.aethra.repository.DungeonFloorRepository;
import com.aethra.repository.HeroPowerRepository;
import com.aethra.repository.HeroRepository;
import com.aethra.support.FakeEngineClient;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/**
 * Unit tests of the battle rules. Repositories are Mockito mocks and the C++ engine is
 * replaced by a FakeEngineClient, so no database and no process are involved.
 * Floor 3 = a slime (hp 24, Splash 4, rewards 14 xp / 8 coins), as in the seed data.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BattleServiceTest {
    @Mock HeroRepository heroes;
    @Mock DungeonFloorRepository floors;
    @Mock HeroPowerRepository heroPowers;
    @Mock BattleStateRepository battles;
    @Mock LootService loot;
    @Mock QuestService quests;
    @Mock RunService runs;
    @Mock StoryFlagService flags;

    final FakeEngineClient engine = new FakeEngineClient();
    BattleService service;
    Hero hero;
    List<HeroPower> slots;
    DungeonFloor floor;

    @BeforeEach
    void setUp() {
        service = new BattleService(heroes, floors, heroPowers, battles, engine, new ProgressionService(), loot, quests, runs, flags);
        hero = new Hero("Aria", "female", new ClassDef((short) 1, "Warrior", 60, 10));
        hero.setId(7L);
        hero.setCurrentFloor(3);
        slots = List.of(
                new HeroPower(7L, 1, (short) 1, new Power("Slash", "damage", 7, 0)),
                new HeroPower(7L, 2, (short) 1, new Power("Guard", "guard", 50, 1)),
                new HeroPower(7L, 3, (short) 1, new Power("Power Strike", "damage", 12, 2)),
                new HeroPower(7L, 4, (short) 1, new Power("Whirlwind", "damage", 9, 2)));
        floor = new DungeonFloor(3, "slime", "Slime", 24, "Splash", 4, 14, 8);

        when(heroes.findByIdForUpdate(7L)).thenReturn(Optional.of(hero));
        when(floors.findById(3)).thenReturn(Optional.of(floor));
        when(heroPowers.findByIdHeroIdOrderByIdSlot(7L)).thenReturn(slots);
        when(battles.findById(7L)).thenReturn(Optional.empty());
    }

    /** A fight already in progress on floor 3 with the slime at `enemyHp`. */
    private BattleState ongoing(int enemyHp) {
        BattleState st = new BattleState(7L);
        st.begin(3, enemyHp);
        when(battles.findById(7L)).thenReturn(Optional.of(st));
        return st;
    }

    @Test
    void winningMovesTheHeroToTheNextFloorAndPaysTheRewards() {
        engine.enqueue(new EngineResponse(24, 0, 60, 0, "Aria slashes Slime for 24."));

        BattleResponse r = service.fight(7L, "Slash");

        assertThat(r.won()).isTrue();
        assertThat(r.lost()).isFalse();
        assertThat(r.status()).isEqualTo("WON");
        assertThat(r.summary()).isEqualTo("Aria slashes Slime for 24.");
        assertThat(r.enemyHp()).isZero();
        assertThat(hero.getCurrentFloor()).isEqualTo(4);
        assertThat(r.currentFloor()).isEqualTo(4);
        assertThat(hero.getXp()).isEqualTo(14);
        assertThat(hero.getCoins()).isEqualTo(8);
        assertThat(r.xpGained()).isEqualTo(14);
        assertThat(r.coinsGained()).isEqualTo(8);
        assertThat(engine.calls).hasSize(1);               // a dead enemy does not strike back
        verify(battles, never()).save(any());
    }

    @Test
    void winningRollsLootAndAdvancesQuestsWithTheBattleSeedInTheSameTurn() {
        Item potion = new Item("Health Potion", "potion", 25, "heal_hp", 30, new BigDecimal("0.2000"), 1, false);
        potion.setId(4);
        when(loot.rollAndGrant(eq(hero), eq(floor), anyLong())).thenReturn(Optional.of(potion));
        when(quests.recordKill(eq(hero), eq("slime"), anyLong()))
                .thenReturn(List.of(new QuestUpdateView(1, "Slime cleanup", 5, 5, true, "30 coins + Health Potion")));
        engine.enqueue(new EngineResponse(24, 0, 60, 0, "Aria slashes Slime for 24."));

        BattleResponse r = service.fight(7L, "Slash");

        // the hero's battle seed of this turn (hero 7, turn 1) is used for both the loot and the quest rewards
        verify(loot).rollAndGrant(hero, floor, 7_000_002L);
        verify(quests).recordKill(hero, "slime", 7_000_002L);
        assertThat(r.loot().name()).isEqualTo("Health Potion");
        assertThat(r.questUpdates()).hasSize(1);
        assertThat(r.questUpdates().get(0).completed()).isTrue();
        assertThat(hero.getCurrentFloor()).isEqualTo(4);     // and the hero still moves up
    }

    @Test
    void aFightThatIsNotWonGivesNoLootAndNoQuestProgress() {
        engine.enqueue(new EngineResponse(5, 0, 60, 19, "Aria slashes Slime for 5."))
              .enqueue(new EngineResponse(3, 0, 19, 57, "Slime uses Splash on Aria for 3."));
        BattleResponse r = service.fight(7L, "Slash");

        assertThat(r.status()).isEqualTo("ONGOING");
        assertThat(r.loot()).isNull();
        assertThat(r.questUpdates()).isEmpty();
        verify(loot, never()).rollAndGrant(any(), any(), anyLong());
        verify(quests, never()).recordKill(any(), any(), anyLong());
    }

    @Test
    void winningWithEnoughXpLevelsTheHeroUpAndOffersAPower() {
        hero.setXp(95);                                    // +14 xp = 109 -> level 2 with 9 xp left
        engine.enqueue(new EngineResponse(24, 0, 60, 0, "Aria slashes Slime for 24."));

        BattleResponse r = service.fight(7L, "Slash");

        assertThat(r.levelsGained()).isEqualTo(1);
        assertThat(hero.getLevel()).isEqualTo(2);
        assertThat(hero.getXp()).isEqualTo(9);
        assertThat(hero.getMaxHp()).isEqualTo(70);
        assertThat(hero.getPendingPowerPicks()).isEqualTo(1);
        assertThat(r.powersToLearn()).isEqualTo(1);
    }

    @Test
    void losingSetsTheHeroHpToZero() {
        engine.enqueue(new EngineResponse(5, 0, 60, 19, "Aria slashes Slime for 5."))
              .enqueue(new EngineResponse(70, 0, 19, 0, "Slime uses Splash on Aria for 70."));

        BattleResponse r = service.fight(7L, "Slash");

        assertThat(r.lost()).isTrue();
        assertThat(r.won()).isFalse();
        assertThat(r.status()).isEqualTo("LOST");
        assertThat(hero.getHp()).isZero();
        assertThat(r.heroHp()).isZero();
        assertThat(hero.getCurrentFloor()).isEqualTo(3);   // no progress
        assertThat(hero.getCoins()).isZero();
    }

    @Test
    void aPowerOnCooldownIsRefusedWith409AndTheEngineIsNotCalled() {
        ongoing(19);
        slots.get(2).setCooldownRemaining(2);              // Power Strike still cooling down

        assertThatThrownBy(() -> service.fight(7L, "Power Strike"))
                .isInstanceOfSatisfying(ConflictException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(409);
                    assertThat(e.getCode()).isEqualTo("POWER_ON_COOLDOWN");
                });
        assertThat(engine.calls).isEmpty();
        assertThat(hero.getHp()).isEqualTo(60);
    }

    @Test
    void aPowerThatIsNotInTheFourSlotsIsRefusedWith400() {
        assertThatThrownBy(() -> service.fight(7L, "Earthquake"))
                .isInstanceOfSatisfying(BadRequestException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(400);
                    assertThat(e.getCode()).isEqualTo("POWER_NOT_EQUIPPED");
                });
        assertThat(engine.calls).isEmpty();
    }

    @Test
    void aTurnKeepsBothHpValuesStartsTheCooldownAndTicksTheOthers() {
        BattleState st = ongoing(24);
        slots.get(3).setCooldownRemaining(1);              // Whirlwind has 1 turn left
        engine.enqueue(new EngineResponse(13, 0, 60, 11, "Aria uses Power Strike on Slime for 13."))
              .enqueue(new EngineResponse(4, 0, 11, 56, "Slime uses Splash on Aria for 4."));

        BattleResponse r = service.fight(7L, "power strike");   // case does not matter

        assertThat(r.status()).isEqualTo("ONGOING");
        assertThat(r.heroHp()).isEqualTo(56);
        assertThat(r.enemyHp()).isEqualTo(11);
        assertThat(r.turn()).isEqualTo(1);
        assertThat(hero.getHp()).isEqualTo(56);
        assertThat(st.getEnemyHp()).isEqualTo(11);
        assertThat(slots.get(2).getCooldownRemaining()).isEqualTo(2);   // Power Strike: cooldown 2
        assertThat(slots.get(3).getCooldownRemaining()).isZero();       // Whirlwind: 1 -> 0
        verify(battles).save(st);
    }

    @Test
    void usingGuardMakesTheEngineHalveTheEnemyHit() {
        ongoing(24);
        engine.enqueue(new EngineResponse(0, 0, 60, 24, "Aria uses Guard and braces for the next hit."))
              .enqueue(new EngineResponse(2, 0, 24, 58, "Slime uses Splash on Aria for 2. (guarded)"));

        service.fight(7L, "Guard");

        var enemyRequest = engine.calls.get(1);
        assertThat(enemyRequest.attacker().power()).isEqualTo("Splash");
        assertThat(enemyRequest.defender().guarding()).isTrue();
        assertThat(enemyRequest.defender().guardPercent()).isEqualTo(50);
        assertThat(engine.calls.get(0).defender().guarding()).isNull();
    }

    @Test
    void theSeedIsTheHeroIdCombinedWithTheTurnNumber() {
        BattleState st = ongoing(24);
        engine.enqueue(new EngineResponse(1, 0, 60, 23, "x")).enqueue(new EngineResponse(1, 0, 23, 59, "y"))
              .enqueue(new EngineResponse(1, 0, 59, 22, "x")).enqueue(new EngineResponse(1, 0, 22, 58, "y"));

        service.fight(7L, "Slash");
        service.fight(7L, "Slash");

        assertThat(engine.calls).extracting(c -> c.seed())
                .containsExactly(7_000_002L, 7_000_003L, 7_000_004L, 7_000_005L);
        assertThat(st.getTurnCount()).isEqualTo(2);
        // same hero + same turn -> same seed, whatever else happens
        assertThat(BattleService.seed(7L, 1, false)).isEqualTo(BattleService.seed(7L, 1, false));
    }

    @Test
    void theEngineRequestMatchesTheContract() {
        engine.enqueue(new EngineResponse(24, 0, 60, 0, "ok"));
        service.fight(7L, "Slash");

        var req = engine.calls.get(0);
        assertThat(req.attacker().name()).isEqualTo("Aria");
        assertThat(req.attacker().heroClass()).isEqualTo("Warrior");
        assertThat(req.attacker().power()).isEqualTo("Slash");
        assertThat(req.attacker().hp()).isEqualTo(60);
        assertThat(req.attacker().powers()).containsExactly("Slash", "Guard", "Power Strike", "Whirlwind");
        assertThat(req.defender().name()).isEqualTo("Slime");
        assertThat(req.defender().type()).isEqualTo("slime");
        assertThat(req.defender().hp()).isEqualTo(24);
    }

    @Test
    void aDefeatedHeroCannotFightAndTheBossFloorIsClosed() {
        hero.setHp(0);
        assertThatThrownBy(() -> service.fight(7L, "Slash"))
                .isInstanceOfSatisfying(ConflictException.class, e -> assertThat(e.getCode()).isEqualTo("HERO_DEFEATED"));

        hero.setHp(60);
        hero.setCurrentFloor(100);
        when(floors.findById(100)).thenReturn(Optional.of(new DungeonFloor(100, "boss", "Aethra", 5000, "Dungeon Wrath", 60, 1000, 1000)));
        assertThatThrownBy(() -> service.fight(7L, "Slash"))
                .isInstanceOfSatisfying(ConflictException.class, e -> assertThat(e.getCode()).isEqualTo("BOSS_FIGHT_NOT_AVAILABLE"));
        assertThat(engine.calls).isEmpty();
    }

    @Test
    void aMissingHeroIsA404() {
        when(heroes.findByIdForUpdate(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.fight(99L, "Slash"))
                .isInstanceOfSatisfying(com.aethra.error.NotFoundException.class,
                        e -> assertThat(e.getStatus().value()).isEqualTo(404));
    }

    // ---- floor 25: sparing the guard ----------------------------------------------------

    private BattleState guardFight(int streak, boolean guardOnly) {
        hero.setCurrentFloor(25);
        floor = new DungeonFloor(25, "dragon", "Dragon", 280, "Dragon Breath", 25, 80, 52);
        when(floors.findById(25)).thenReturn(Optional.of(floor));
        slots = List.of(
                new HeroPower(7L, 1, (short) 1, new Power("Slash", "damage", 7, 0)),
                new HeroPower(7L, 2, (short) 1, new Power("Guard", "guard", 50, 1)),
                new HeroPower(7L, 3, (short) 1, new Power("Iron Skin", "guard", 75, 3)),
                new HeroPower(7L, 4, (short) 1, new Power("Whirlwind", "damage", 9, 2)));
        when(heroPowers.findByIdHeroIdOrderByIdSlot(7L)).thenReturn(slots);
        BattleState st = new BattleState(7L);
        st.begin(25, 200);
        for (int i = 0; i < streak; i++) st.recordPowerUsed("guard");
        if (!guardOnly) st.recordPowerUsed("damage");
        when(battles.findById(7L)).thenReturn(Optional.of(st));
        return st;
    }

    @Test
    void guardOnlyTurnsOnFloor25LetTheHeroPassWithoutKillingTheGuard() {
        guardFight(1, true);                                          // one guard turn done, this is the second
        engine.enqueue(new EngineResponse(0, 0, 60, 200, "Aria braces for the next hit."))
              .enqueue(new EngineResponse(12, 0, 200, 48, "Dragon uses Dragon Breath on Aria for 12. (guarded)"));

        BattleResponse r = service.fight(7L, "Iron Skin");

        assertThat(r.status()).isEqualTo("WON");
        assertThat(r.currentFloor()).isEqualTo(26);
        assertThat(r.enemyHp()).isEqualTo(200);                       // the guard was not defeated
        verify(flags).onFightEnded(hero, 25, true, false, true, 2);
        verify(loot, never()).rollAndGrant(any(), any(), anyLong()); // no kill, no loot
        verify(quests, never()).recordKill(any(), any(), anyLong());
    }

    @Test
    void aDamagePowerBreaksTheGuardOnlyRule() {
        guardFight(1, true);
        engine.enqueue(new EngineResponse(7, 0, 60, 193, "Aria slashes Dragon for 7."))
              .enqueue(new EngineResponse(12, 0, 193, 48, "Dragon uses Dragon Breath on Aria for 12."));

        BattleResponse r = service.fight(7L, "Slash");

        assertThat(r.status()).isEqualTo("ONGOING");
        assertThat(r.currentFloor()).isEqualTo(25);
        verify(flags, never()).onFightEnded(any(), anyInt(), eq(true), eq(false), anyBoolean(), anyInt());
    }

    @Test
    void killingTheGuardOnFloor25NeverSparesIt() {
        guardFight(1, true);
        engine.enqueue(new EngineResponse(200, 0, 60, 0, "Aria slashes Dragon for 200."));

        BattleResponse r = service.fight(7L, "Iron Skin");           // engine says the guard died anyway
        assertThat(r.status()).isEqualTo("WON");
        verify(flags).onFightEnded(hero, 25, true, true, true, 2);   // enemyDefeated = true: no spared_guard
    }
}
