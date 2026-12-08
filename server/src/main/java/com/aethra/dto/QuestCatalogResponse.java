package com.aethra.dto;

import java.time.LocalDate;
import java.util.List;

/** GET /api/quests: today's date (UTC), today's daily quest (null if there are no creator quests) and all quests. */
public record QuestCatalogResponse(LocalDate date, QuestView dailyQuest, List<QuestView> quests) {
}
