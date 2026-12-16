package com.aethra.dto;

/**
 * Result of one boss turn. status: "ongoing" | "phase_changed" | "won" | "lost".
 * `ending` and `run` are filled only when the fight is over (won/lost), never before.
 * The boss hp is a percentage; `bossMove` is the move the server chose for the boss
 * (null if the boss died before it could answer).
 */
public record BossBattleResponse(String summary, String bossSummary, int heroHp, int heroMaxHp, int bossHpPercent,
                                 int phase, String bossMove, String status, int turn,
                                 int xpGained, int coinsGained, int levelsGained,
                                 String ending, RunSummary run) {
}
