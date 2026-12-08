package com.aethra.dto;

import com.aethra.entity.Item;

/** The item a won fight dropped. */
public record LootView(Integer itemId, String name, String type) {
    public static LootView of(Item i) { return new LootView(i.getId(), i.getName(), i.getItemType()); }
}
