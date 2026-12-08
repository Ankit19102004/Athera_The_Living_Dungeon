package com.aethra.entity;

import jakarta.persistence.*;

/**
 * One of a hero's 4 active power slots (table `player_powers`).
 * Also remembers how many turns of cooldown the power still has in the current fight.
 */
@Entity
@Table(name = "player_powers")
public class HeroPower {
    @EmbeddedId
    private HeroPowerId id;
    @Column(name = "class_id", nullable = false)
    private Short classId;                   // part of the composite FK that keeps powers in-class
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "power_id", nullable = false)
    private Power power;
    @Column(name = "cooldown_remaining", nullable = false)
    private int cooldownRemaining = 0;

    protected HeroPower() {}
    public HeroPower(Long heroId, int slot, Short classId, Power power) {
        this.id = new HeroPowerId(heroId, slot); this.classId = classId; this.power = power;
    }
    public HeroPowerId getId() { return id; }
    public int getSlot() { return id.getSlot(); }
    public Power getPower() { return power; }
    public void setPower(Power power) { this.power = power; }
    public int getCooldownRemaining() { return cooldownRemaining; }
    public void setCooldownRemaining(int n) { this.cooldownRemaining = Math.max(0, n); }
}
