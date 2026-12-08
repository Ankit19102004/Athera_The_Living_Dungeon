package com.aethra.dto;

import java.util.List;

/** The hero's coins and inventory: returned by the inventory, buy and sell endpoints. */
public record InventoryResponse(int coins, List<InventoryEntryView> inventory) {
}
