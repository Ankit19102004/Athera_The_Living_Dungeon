package com.aethra.dto;

/** One leaderboard row. Public data only: no coins, inventory or story flags. */
public record LeaderboardEntry(int rank, String heroName, String heroClass, int level, int floor,
                               String ending, int turns, long timeSeconds) {
}
