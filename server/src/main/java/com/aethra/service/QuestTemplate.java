package com.aethra.service;

/** What a quest generator hands back: everything needed to store a "generated" quest. */
public record QuestTemplate(String title, String giver, String description,
                            String targetEnemyType, int targetCount, int coinReward) {
}
