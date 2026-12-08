package com.aethra.dto;

/** One stack in a hero's inventory. `name` is the generated name for creative items, else the item name. */
public record InventoryEntryView(Integer itemId, String name, String type, int quantity, boolean equipped,
                                 String effectType, int effectValue, int sellPrice, boolean creative) {
}
