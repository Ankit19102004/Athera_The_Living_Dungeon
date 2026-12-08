package com.aethra.dto;

/** Quest progress changed by a won fight. `reward` is a text like "30 coins + Health Potion" when completed. */
public record QuestUpdateView(Integer questId, String title, int progress, int target, boolean completed, String reward) {
}
