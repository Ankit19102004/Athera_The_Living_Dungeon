package com.aethra.dto;

import java.util.List;

/** Result of drinking a potion: hp restored, new hp, and the updated inventory. */
public record PotionUseResponse(int healed, int hp, int maxHp, int coins, List<InventoryEntryView> inventory) {
}
