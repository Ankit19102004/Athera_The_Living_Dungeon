package com.aethra.service;

import com.aethra.dto.BossBattleResponse;
import com.aethra.dto.BossMoveView;
import com.aethra.dto.BossStatusResponse;
import com.aethra.dto.RunSummary;
import com.aethra.engine.EngineClient;
import com.aethra.engine.EngineRequest;
import com.aethra.engine.EngineRequest.Combatant;
import com.aethra.engine.EngineResponse;
import com.aethra.entity.BattleState;
import com.aethra.entity.BossState;
import com.aethra.entity.DungeonFloor;
import com.aethra.entity.EnemyMove;
import com.aethra.entity.Hero;
import com.aethra.entity.HeroPower;
import com.aethra.entity.Power;
import com.aethra.entity.Run;
import com.aethra.error.ConflictException;
import com.aethra.error.NotFoundException;
import com.aethra.repository.BattleStateRepository;
import com.aethra.repository.BossStateRepository;
import com.aethra.repository.DungeonFloorRepository;
import com.aethra.repository.EnemyMoveRepository;
import com.aethra.repository.HeroPowerRepository;
import com.aethra.repository.HeroRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The floor-100 fight against the Hollow King. One call = one turn, like a normal battle: lock the hero,
 * hero attacks, phase check, boss answers with the move the SERVER chose, then everything (hero hp, boss hp,
 * boss phase, flags, run, ending) is saved in this single transaction.
 * The C++ engine decides every damage number; the boss hp, power values and moves come from the database.
 */
@Service
public class BossService {
    public static final int BOSS_FLOOR = 100;

    private final HeroRepository heroes;
    private final DungeonFloorRepository floors;
    private final HeroPowerRepository heroPowers;
    private final BattleStateRepository battles;
    private final BossStateRepository bosses;
    private final EnemyMoveRepository moves;
    private final EngineClient engine;
    private final BossPhaseService phases;
    private final StoryFlagService flags;
    private final EndingService endings;
    private final RunService runs;
    private final ProgressionService progression;

    public BossService(HeroRepository heroes, DungeonFloorRepository floors, HeroPowerRepository heroPowers,
                       BattleStateRepository battles, BossStateRepository bosses, EnemyMoveRepository moves,
                       EngineClient engine, BossPhaseService phases, StoryFlagService flags, EndingService endings,
                       RunService runs, ProgressionService progression) {
        this.heroes = heroes; this.floors = floors; this.heroPowers = heroPowers; this.battles = battles;
        this.bosses = bosses; this.moves = moves; this.engine = engine; this.phases = phases;
        this.flags = flags; this.endings = endings; this.runs = runs; this.progression = progression;
    }

    /** GET /boss: phase, boss hp in percent and the moves the hero can see in this phase. */
    @Transactional(readOnly = true)
    public BossStatusResponse status(Long heroId) {
        Hero hero = heroes.findById(heroId).orElseThrow(() -> heroNotFound(heroId));
        requireBossFloor(hero);
        DungeonFloor floor = bossFloor();
        BossState boss = bosses.findById(heroId).orElse(null);
        int phase = boss == null ? 1 : boss.getPhase();
        int percent = boss == null ? 100 : percent(boss.getBossHp(), boss.getBossMaxHp());
        List<BossMoveView> visible = moves.findByEnemyTypeOrderById("boss").stream()
                .filter(m -> m.isVisible() && m.getMinPhase() <= phase)
                .map(m -> new BossMoveView(m.getName(), m.isIgnoresGuard(), m.getCooldown())).toList();
        return new BossStatusResponse(floor.getEnemyName(), phase, percent, visible);
    }

    /** POST /boss/battles: play one turn against the boss. */
    @Transactional
    public BossBattleResponse fight(Long heroId, String requestedPower) {
        // a. checks
        Hero hero = heroes.findByIdForUpdate(heroId).orElseThrow(() -> heroNotFound(heroId));
        requireBossFloor(hero);
        if (hero.getHp() <= 0)
            throw new ConflictException("HERO_DEFEATED", "This hero has no hp left and cannot fight.");
        runs.requireActive(heroId);
        DungeonFloor floor = bossFloor();

        List<HeroPower> slots = heroPowers.findByIdHeroIdOrderByIdSlot(heroId);
        BossState boss = bosses.findById(heroId).orElseGet(() -> bosses.save(new BossState(heroId, floor.getEnemyHp())));
        BattleState state = battles.findById(heroId).orElseGet(() -> new BattleState(heroId));
        if (state.getFloorNumber() == null || state.getFloorNumber() != BOSS_FLOOR) {
            state.begin(BOSS_FLOOR, boss.getBossHp());
            slots.forEach(s -> s.setCooldownRemaining(0));
        }
        HeroPower chosen = PowerRules.pick(slots, requestedPower);       // 400 not equipped / 409 on cooldown
        Power power = chosen.getPower();

        int turn = state.getTurnCount() + 1;
        state.setTurnCount(turn);
        state.setHeroGuarding(false);
        runs.recordTurn(hero);                                           // the run starts at the first turn
        List<String> slotNames = slots.stream().map(s -> s.getPower().getName()).toList();

        // b. the hero attacks (engine)
        EngineResponse heroTurn = engine.resolve(new EngineRequest(
                Combatant.hero(hero.getName(), hero.getHeroClass(), hero.getLevel(), hero.getHp(), hero.getMaxHp(),
                        slotNames, power.getName(), false, 50),
                Combatant.enemy(floor.getEnemyName(), floor.getEnemyType(), BOSS_FLOOR,
                        boss.getBossHp(), boss.getBossMaxHp(), null),
                BattleService.seed(heroId, turn, false)));
        hero.setHp(heroTurn.attackerHp());
        boss.setBossHp(heroTurn.defenderHp());
        PowerRules.updateCooldowns(slots, chosen);
        if ("guard".equals(power.getType())) {
            state.setHeroGuarding(true);
            state.setHeroGuardPercent(power.getValue());
        }

        // c. boss defeated: reward, flags, ending, run summary
        if (boss.getBossHp() <= 0) {
            if (boss.getPhase() == 1) flags.onBossPhaseOneEnded(hero);   // killed straight out of phase 1
            int xp = floor.getXpReward(), coins = floor.getCoinReward();
            hero.setCoins(hero.getCoins() + coins);
            int levels = progression.applyXp(hero, xp);
            String ending = endings.endingFor(heroId, true);
            Run run = runs.finish(hero, ending, true);
            endFight(state, slots, boss);
            return new BossBattleResponse(heroTurn.summary(), null, hero.getHp(), hero.getMaxHp(), 0,
                    boss.getPhase(), null, "won", turn, xp, coins, levels, ending, RunService.summary(run));
        }

        // d. phase change: saved right here, exactly once
        boolean phaseChanged = phases.advanceIfNeeded(boss, hero);

        // e. the boss answers with the move the server picked
        List<EnemyMove> all = moves.findByEnemyTypeOrderById("boss");
        EnemyMove move = BossMoveSelector.choose(all, boss.getPhase(), boss.getSpecialCooldown(),
                BattleService.seed(heroId, turn, true));
        boss.setSpecialCooldown(BossMoveSelector.nextSpecialCooldown(move, boss.getSpecialCooldown()));
        boolean guarded = state.isHeroGuarding() && !move.isIgnoresGuard();   // Hollow Gaze cannot be guarded
        EngineResponse bossTurn = engine.resolve(new EngineRequest(
                Combatant.enemyMove(floor.getEnemyName(), floor.getEnemyType(), BOSS_FLOOR,
                        boss.getBossHp(), boss.getBossMaxHp(), move.getName(), move.getPowerType(), move.getPowerValue()),
                Combatant.hero(hero.getName(), hero.getHeroClass(), hero.getLevel(), hero.getHp(), hero.getMaxHp(),
                        slotNames, null, guarded, state.getHeroGuardPercent()),
                BattleService.seed(heroId, turn, true)));
        hero.setHp(bossTurn.defenderHp());

        // f. hero defeated: Lost Crown
        if (hero.getHp() <= 0) {
            hero.setHp(0);
            String ending = endings.endingFor(heroId, false);
            Run run = runs.finish(hero, ending, false);
            endFight(state, slots, boss);
            return new BossBattleResponse(heroTurn.summary(), bossTurn.summary(), 0, hero.getMaxHp(),
                    percent(boss.getBossHp(), boss.getBossMaxHp()), boss.getPhase(), move.getName(),
                    "lost", turn, 0, 0, 0, ending, RunService.summary(run));
        }

        state.setEnemyHp(boss.getBossHp());
        battles.save(state);
        bosses.save(boss);
        return new BossBattleResponse(heroTurn.summary(), bossTurn.summary(), hero.getHp(), hero.getMaxHp(),
                percent(boss.getBossHp(), boss.getBossMaxHp()), boss.getPhase(), move.getName(),
                phaseChanged ? "phase_changed" : "ongoing", turn, 0, 0, 0, null, null);
    }

    /** Hp in percent, rounded UP so a living boss never shows 0%. */
    static int percent(int hp, int max) {
        return hp <= 0 ? 0 : (int) Math.ceil(hp * 100.0 / max);
    }

    private DungeonFloor bossFloor() {
        return floors.findById(BOSS_FLOOR)
                .orElseThrow(() -> new NotFoundException("FLOOR_NOT_FOUND", "Floor 100 does not exist"));
    }

    private static void requireBossFloor(Hero hero) {
        if (hero.getCurrentFloor() != BOSS_FLOOR)
            throw new ConflictException("NOT_ON_BOSS_FLOOR", "The Hollow King waits on floor 100; this hero is on floor "
                    + hero.getCurrentFloor() + ".");
    }

    /** The fight is over: forget the fight state and clear the cooldowns (the boss row stays as the record). */
    private void endFight(BattleState state, List<HeroPower> slots, BossState boss) {
        slots.forEach(s -> s.setCooldownRemaining(0));
        battles.delete(state);
        bosses.save(boss);
    }

    private static NotFoundException heroNotFound(Long id) {
        return new NotFoundException("HERO_NOT_FOUND", "No hero with id " + id);
    }
}
