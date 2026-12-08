package com.aethra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

/** Composite primary key of `inventory`: (hero, item). */
@Embeddable
public class InventoryItemId implements Serializable {
    @Column(name = "player_id")
    private Long heroId;
    @Column(name = "item_id")
    private Integer itemId;

    protected InventoryItemId() {}
    public InventoryItemId(Long heroId, Integer itemId) { this.heroId = heroId; this.itemId = itemId; }
    public Long getHeroId() { return heroId; }
    public Integer getItemId() { return itemId; }
    @Override public boolean equals(Object o) {
        return o instanceof InventoryItemId i && Objects.equals(heroId, i.heroId) && Objects.equals(itemId, i.itemId);
    }
    @Override public int hashCode() { return Objects.hash(heroId, itemId); }
}
