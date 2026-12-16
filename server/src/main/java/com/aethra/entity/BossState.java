package com.aethra.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * The boss fight of one hero (table `boss_state`): phase, boss hp and the cooldown of the
 * boss's special move. The phase column is written when phase 2 starts, in the same
 * transaction as the turn, so a reload never repeats the phase change.
 */
@Entity
@Table(name = "boss_state")
public class BossState {
    @Id
    @Column(name = "hero_id")
    private Long heroId;
    @Column(nullable = false)
    private int phase = 1;
    @Column(name = "boss_hp", nullable = false)
    private int bossHp;
    @Column(name = "boss_max_hp", nullable = false)
    private int bossMaxHp;
    @Column(name = "special_cooldown", nullable = false)
    private int specialCooldown;
    @Column(name = "phase_changed_at")
    private Instant phaseChangedAt;

    protected BossState() {}
    public BossState(Long heroId, int bossMaxHp) { this.heroId = heroId; this.bossHp = bossMaxHp; this.bossMaxHp = bossMaxHp; }

    /** Starts phase 2. Does nothing (returns false) if phase 2 already started. */
    public boolean enterPhase2(Instant now) {
        if (phase >= 2) return false;
        phase = 2; phaseChangedAt = now;
        return true;
    }

    public Long getHeroId() { return heroId; }
    public int getPhase() { return phase; }
    public int getBossHp() { return bossHp; }
    public void setBossHp(int hp) { this.bossHp = Math.max(0, hp); }
    public int getBossMaxHp() { return bossMaxHp; }
    public int getSpecialCooldown() { return specialCooldown; }
    public void setSpecialCooldown(int c) { this.specialCooldown = Math.max(0, c); }
    public Instant getPhaseChangedAt() { return phaseChangedAt; }
}
