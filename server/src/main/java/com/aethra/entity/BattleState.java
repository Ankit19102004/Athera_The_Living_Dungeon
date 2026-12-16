package com.aethra.entity;

import jakarta.persistence.*;

/**
 * The fight in progress for a hero (table `battle_states`, at most one row per hero).
 * Keeps what the engine does not remember between calls: the enemy's hp, the turn
 * counter (used for the seed) and whether the hero is guarding.
 */
@Entity
@Table(name = "battle_states")
public class BattleState {
    @Id
    @Column(name = "player_id")
    private Long heroId;
    @Column(name = "floor_number", nullable = false)
    private Integer floorNumber;
    @Column(name = "enemy_hp", nullable = false)
    private int enemyHp;
    @Column(name = "turn_count", nullable = false)
    private int turnCount;
    @Column(name = "hero_guarding", nullable = false)
    private boolean heroGuarding;
    @Column(name = "hero_guard_percent", nullable = false)
    private int heroGuardPercent = 50;

    /** Floor-25 "spare the guard" tracking: true until a non-guard power is used; streak = guard turns so far. */
    @Column(name = "guard_only", nullable = false)
    private boolean guardOnly = true;
    @Column(name = "guard_streak", nullable = false)
    private int guardStreak;

    protected BattleState() {}
    public BattleState(Long heroId) { this.heroId = heroId; }

    /** (Re)start a fight on `floor` against an enemy with `enemyHp`. */
    public void begin(int floor, int enemyHp) {
        this.floorNumber = floor; this.enemyHp = enemyHp; this.turnCount = 0;
        this.heroGuarding = false; this.heroGuardPercent = 50;
        this.guardOnly = true; this.guardStreak = 0;
    }
    public boolean isGuardOnly() { return guardOnly; }
    public int getGuardStreak() { return guardStreak; }
    /** Records the type of the power the hero just used: a guard power extends the streak, anything else ends the "guard only" rule. */
    public void recordPowerUsed(String powerType) {
        if ("guard".equals(powerType)) guardStreak++; else guardOnly = false;
    }
    public Long getHeroId() { return heroId; }
    public Integer getFloorNumber() { return floorNumber; }
    public int getEnemyHp() { return enemyHp; }
    public void setEnemyHp(int enemyHp) { this.enemyHp = Math.max(0, enemyHp); }
    public int getTurnCount() { return turnCount; }
    public void setTurnCount(int turnCount) { this.turnCount = turnCount; }
    public boolean isHeroGuarding() { return heroGuarding; }
    public void setHeroGuarding(boolean g) { this.heroGuarding = g; }
    public int getHeroGuardPercent() { return heroGuardPercent; }
    public void setHeroGuardPercent(int p) { this.heroGuardPercent = p; }
}
