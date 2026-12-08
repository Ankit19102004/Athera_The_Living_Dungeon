package com.aethra.dto;

/**
 * A quest as the client sees it.
 * status: "available" (not accepted yet), "active" or "done"; progress counts defeated enemies.
 * For random_reward quests `randomReward` is true and the coin/item reward is decided on completion.
 */
public record QuestView(Integer id, String title, String giver, String description, String type,
                        String targetEnemyType, int targetCount, int coinReward, String itemReward,
                        boolean randomReward, boolean daily, String status, int progress) {
}
