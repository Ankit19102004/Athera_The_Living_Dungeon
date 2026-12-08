package com.aethra.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * An item stack a hero owns (table `inventory`): one row per (hero, item) with a quantity.
 * `customName` holds the generated name of a "creative" item (null for normal items).
 */
@Entity
@Table(name = "inventory")
public class InventoryItem {
    @EmbeddedId
    private InventoryItemId id;
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @MapsId("itemId")
    @JoinColumn(name = "item_id")
    private Item item;
    @Column(nullable = false)
    private int quantity = 1;
    @Column(nullable = false)
    private boolean equipped = false;
    @Column(name = "custom_name", length = 80)
    private String customName;
    @Column(name = "acquired_at", insertable = false, updatable = false)   // database default now()
    private Instant acquiredAt;

    protected InventoryItem() {}
    public InventoryItem(Long heroId, Item item, int quantity) {
        this.id = new InventoryItemId(heroId, item.getId());
        this.item = item;
        this.quantity = quantity;
    }

    public InventoryItemId getId() { return id; }
    public Item getItem() { return item; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public boolean isEquipped() { return equipped; }
    public void setEquipped(boolean equipped) { this.equipped = equipped; }
    public String getCustomName() { return customName; }
    public void setCustomName(String customName) { this.customName = customName; }
    public Instant getAcquiredAt() { return acquiredAt; }
}
