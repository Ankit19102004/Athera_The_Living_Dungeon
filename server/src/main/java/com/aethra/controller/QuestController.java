package com.aethra.controller;

import com.aethra.dto.HeroQuestsResponse;
import com.aethra.dto.QuestCatalogResponse;
import com.aethra.dto.QuestView;
import com.aethra.service.QuestService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** HTTP endpoints for quests. Only HTTP here; the rules are in QuestService. */
@RestController
@RequestMapping("/api")
public class QuestController {
    private final QuestService questService;

    public QuestController(QuestService questService) { this.questService = questService; }

    /** GET /api/quests?heroId=1: all quests with the hero's status, plus today's daily quest. */
    @GetMapping("/quests")
    public QuestCatalogResponse catalog(@RequestParam Long heroId) { return questService.catalog(heroId); }

    /** POST /api/heroes/{id}/quests/{questId}/accept */
    @PostMapping("/heroes/{id}/quests/{questId}/accept")
    public QuestView accept(@PathVariable Long id, @PathVariable Integer questId) {
        return questService.accept(id, questId);
    }

    /** GET /api/heroes/{id}/quests: active and completed quests with progress. */
    @GetMapping("/heroes/{id}/quests")
    public HeroQuestsResponse heroQuests(@PathVariable Long id) { return questService.heroQuests(id); }
}
