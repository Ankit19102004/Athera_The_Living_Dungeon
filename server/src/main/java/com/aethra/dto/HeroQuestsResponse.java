package com.aethra.dto;

import java.util.List;

/** GET /api/heroes/{id}/quests: the hero's active and completed quests with progress. */
public record HeroQuestsResponse(List<QuestView> active, List<QuestView> completed) {
}
