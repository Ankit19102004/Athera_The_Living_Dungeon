package com.aethra.dto;

import java.util.List;

/**
 * Result of one battle turn (the hero acts, then the enemy answers if it is still alive).
 * status is ONGOING, WON or LOST; `won` / `lost` repeat it as booleans.
 * On the winning turn: xpGained, coinsGained, levelsGained, `loot` (the dropped item or null)
 * and `questUpdates` (every quest whose progress changed) are filled in.
 */
public record BattleResponse(
        String summary,          // what the hero did (the engine's text)
        String enemySummary,     // what the enemy did in return, or null
        int heroHp, int heroMaxHp, int enemyHp, int turn,
        String status, boolean won, boolean lost,
        int xpGained, int coinsGained, int levelsGained,
        int currentFloor, int powersToLearn,
        LootView loot, List<QuestUpdateView> questUpdates) {
}
