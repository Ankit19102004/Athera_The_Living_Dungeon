package com.aethra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

/** Composite primary key of `player_powers`: (hero, slot 1..4). */
@Embeddable
public class HeroPowerId implements Serializable {
    @Column(name = "player_id")
    private Long heroId;
    @Column(name = "slot")
    private Short slot;

    protected HeroPowerId() {}
    public HeroPowerId(Long heroId, int slot) { this.heroId = heroId; this.slot = (short) slot; }
    public Long getHeroId() { return heroId; }
    public int getSlot() { return slot; }
    @Override public boolean equals(Object o) {
        return o instanceof HeroPowerId h && Objects.equals(heroId, h.heroId) && Objects.equals(slot, h.slot);
    }
    @Override public int hashCode() { return Objects.hash(heroId, slot); }
}
