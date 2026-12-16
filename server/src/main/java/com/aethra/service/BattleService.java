package com.aethra.service;

import com.aethra.dto.BattleResponse;
import com.aethra.dto.LootView;
import com.aethra.dto.QuestUpdateView;
import com.aethra.engine.EngineClient;
import com.aethra.engine.EngineRequest;
import com.aethra.engine.EngineRequest.Combatant;
import com.aethra.engine.EngineResponse;
import com.aethra.entity.BattleState;
import com.aethra.entity.DungeonFloor;
import com.aethra.entity.Hero;
import com.aethra.entity.HeroPower;
import com.aethra.entity.Item;
import com.aethra.entity.Power;
import com.aethra.error.ConflictException;
import com.aethra.error.NotFoundException;
import com.aethra.repository.BattleStateRepository;
import com.aethra.repository.DungeonFloorRepository;
import com.aethra.repository.HeroPowerRepository;
import com.aethra.repository.HeroRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The battle rules. One call = one turn: the hero uses a power, and if the enemy survives
 * it answers with its own power. Everything runs in ONE transaction that starts by locking
 * the hero row (SELECT ... FOR UPDATE), so two requests for the same hero can never run
 * a fight at the same time. The damage maths itself is done by the C++ engine.
 * A won fight also pays xp and coins, rolls the loot, advances the hero's quests and moves the
 * hero up a floor, all in this same transaction: nothing is saved half-way.
 */
@Service
public class BattleService {
    static final int MAX_FLOOR = 100;

    private final HeroRepository heroes;
    private final DungeonFloorRepository floors;
    private final HeroPowerRepository heroPowers;
    private final BattleStateRepository battles;
    private final EngineClient engine;
    private final ProgressionService progression;
    private final LootService loot;
    private final QuestService quests;
    private final RunService runs;
    private final StoryFlagService flags;

    public BattleService(HeroRepository heroes, DungeonFloorRepository floors, HeroPowerRepository heroPowers,
                         BattleStateRepository battles, EngineClient engine, ProgressionService progression,
                         LootService loot, QuestService quests,
                         RunService runs, StoryFlagService flags) {
        this.heroes = heroes; this.floors = floors; this.heroPowers = heroPowers;
        this.battles = battles; this.engine = engine; this.progression = progression;
        this.loot = loot; this.quests = quests; this.runs = runs; this.flags = flags;
    }

    @Transactional
    public BattleResponse fight(Long heroId, String requestedPower) {
        // a. load the hero (row lock) and the enemy of its floor
        Hero hero = heroes.findByIdForUpdate(heroId)
                .orElseThrow(() -> new NotFoundException("HERO_NOT_FOUND", "No hero with id " + heroId));
        if (hero.getHp() <= 0)
            throw new ConflictException("HERO_DEFEATED", "This hero has no hp left and cannot fight.");
        DungeonFloor floor = floors.findById(hero.getCurrentFloor())
                .orElseThrow(() -> new NotFoundException("FLOOR_NOT_FOUND", "Floor " + hero.getCurrentFloor() + " does not exist"));
        if (floor.isBoss())
            throw new ConflictException("BOSS_FIGHT_NOT_AVAILABLE",
                    "The Hollow King is fought with POST /api/heroes/{id}/boss/battles.");
        runs.requireActive(heroId);                            // a finished run cannot fight any more

        // continue the fight in progress, or start a new one with fresh cooldowns
        List<HeroPower> slots = heroPowers.findByIdHeroIdOrderByIdSlot(heroId);
        BattleState state = battles.findById(heroId).orElseGet(() -> new BattleState(heroId));
        if (state.getFloorNumber() == null || !state.getFloorNumber().equals(hero.getCurrentFloor())) {
            state.begin(floor.getFloorNumber(), floor.getEnemyHp());
            slots.forEach(s -> s.setCooldownRemaining(0));
        }

        // b. the power must be one of the 4 active slots and ready
        HeroPower chosen = PowerRules.pick(slots, requestedPower);
        Power power = chosen.getPower();

        int turn = state.getTurnCount() + 1;
        state.setTurnCount(turn);
        state.setHeroGuarding(false);                          // last turn's guard ends when the hero acts again
        state.recordPowerUsed(power.getType());                // floor 25: tracks the guard-only rule
        runs.recordTurn(hero);                                 // the run starts at the first turn
        List<String> slotNames = slots.stream().map(s -> s.getPower().getName()).toList();

        // c. hero attacks (the engine does the maths)
        EngineResponse heroTurn = engine.resolve(new EngineRequest(
                Combatant.hero(hero.getName(), hero.getHeroClass(), hero.getLevel(), hero.getHp(), hero.getMaxHp(),
                        slotNames, power.getName(), false, 50),
                Combatant.enemy(floor.getEnemyName(), floor.getEnemyType(), floor.getFloorNumber(),
                        state.getEnemyHp(), floor.getEnemyHp(), null),
                seed(heroId, turn, false)));
        // d. keep the new hp values and the cooldowns
        hero.setHp(heroTurn.attackerHp());
        state.setEnemyHp(heroTurn.defenderHp());
        PowerRules.updateCooldowns(slots, chosen);
        if ("guard".equals(power.getType())) {
            state.setHeroGuarding(true);
            state.setHeroGuardPercent(power.getValue());
        }

        // e. enemy defeated: everything below happens in this one transaction
        if (state.getEnemyHp() <= 0) {
            long winSeed = seed(heroId, turn, false);              // the hero's battle seed: drops are repeatable
            // 1. xp and coins from the floor
            int xp = floor.getXpReward(), coins = floor.getCoinReward();
            hero.setCoins(hero.getCoins() + coins);
            int levels = progression.applyXp(hero, xp);
            // 2. loot drop (goes straight into the inventory)
            Optional<Item> drop = loot.rollAndGrant(hero, floor, winSeed);
            flags.onLoot(hero, drop);                              // Ember Lantern -> found_lantern
            flags.onFightEnded(hero, floor.getFloorNumber(), true, true, state.isGuardOnly(), state.getGuardStreak());
            // 3. + 4. quest progress; a quest that reaches its target is done and pays its reward once
            List<QuestUpdateView> questUpdates = quests.recordKill(hero, floor.getEnemyType(), winSeed);
            // 5. next floor
            hero.setCurrentFloor(Math.min(MAX_FLOOR, hero.getCurrentFloor() + 1));
            endBattle(state, slots);
            return new BattleResponse(heroTurn.summary(), null, hero.getHp(), hero.getMaxHp(), 0, turn,
                    "WON", true, false, xp, coins, levels, hero.getCurrentFloor(), hero.getPendingPowerPicks(),
                    drop.map(LootView::of).orElse(null), questUpdates);
        }

        // the enemy answers
        EngineResponse enemyTurn = engine.resolve(new EngineRequest(
                Combatant.enemy(floor.getEnemyName(), floor.getEnemyType(), floor.getFloorNumber(),
                        state.getEnemyHp(), floor.getEnemyHp(), floor.getEnemyPowerName()),
                Combatant.hero(hero.getName(), hero.getHeroClass(), hero.getLevel(), hero.getHp(), hero.getMaxHp(),
                        slotNames, null, state.isHeroGuarding(), state.getHeroGuardPercent()),
                seed(heroId, turn, true)));
        hero.setHp(enemyTurn.defenderHp());

        // f. hero defeated
        if (hero.getHp() <= 0) {
            hero.setHp(0);
            flags.onFightEnded(hero, floor.getFloorNumber(), false, false, state.isGuardOnly(), state.getGuardStreak());
            endBattle(state, slots);
            return new BattleResponse(heroTurn.summary(), enemyTurn.summary(), 0, hero.getMaxHp(), state.getEnemyHp(), turn,
                    "LOST", false, true, 0, 0, 0, hero.getCurrentFloor(), hero.getPendingPowerPicks(), null, List.of());
        }

        // floor 25: the guard-only rule is met and the hero is still standing -> the guard lets the hero pass
        if (StoryFlagService.guardRuleMet(floor.getFloorNumber(), state.isGuardOnly(), state.getGuardStreak())) {
            int xp = floor.getXpReward(), coins = floor.getCoinReward();
            hero.setCoins(hero.getCoins() + coins);
            int levels = progression.applyXp(hero, xp);
            flags.onFightEnded(hero, floor.getFloorNumber(), true, false, state.isGuardOnly(), state.getGuardStreak());
            hero.setCurrentFloor(Math.min(MAX_FLOOR, hero.getCurrentFloor() + 1));
            int enemyHp = state.getEnemyHp();
            endBattle(state, slots);
            return new BattleResponse(heroTurn.summary() + " The guard lowers its weapon and lets you pass.",
                    enemyTurn.summary(), hero.getHp(), hero.getMaxHp(), enemyHp, turn, "WON", true, false,
                    xp, coins, levels, hero.getCurrentFloor(), hero.getPendingPowerPicks(), null, List.of());
        }

        battles.save(state);
        return new BattleResponse(heroTurn.summary(), enemyTurn.summary(), hero.getHp(), hero.getMaxHp(), state.getEnemyHp(), turn,
                "ONGOING", false, false, 0, 0, 0, hero.getCurrentFloor(), hero.getPendingPowerPicks(), null, List.of());
    }

    /**
     * Seed = hero id combined with the turn count (and who acts), so a given turn of a given
     * hero always rolls the same numbers. Stays far below 2^53, which is what JSON numbers hold.
     */
    static long seed(Long heroId, int turn, boolean enemyActs) {
        return heroId * 1_000_000L + turn * 2L + (enemyActs ? 1 : 0);
    }

    /** The fight is over: forget the fight state and clear the cooldowns. */
    private void endBattle(BattleState state, List<HeroPower> slots) {
        slots.forEach(s -> s.setCooldownRemaining(0));
        battles.delete(state);
    }
}
