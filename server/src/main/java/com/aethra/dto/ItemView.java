package com.aethra.dto;

import com.aethra.entity.Item;

/** A store item with its price and effect. `creative` items get a generated name later. */
public record ItemView(Integer id, String name, String type, int price, int sellPrice,
                       String effectType, int effectValue, boolean creative, String description) {
    public static ItemView of(Item i) {
        return new ItemView(i.getId(), i.getName(), i.getItemType(), i.getPrice(), i.getSellValue(),
                i.getEffectType(), i.getEffectValue(), i.isCreative(), i.getDescription());
    }
}
