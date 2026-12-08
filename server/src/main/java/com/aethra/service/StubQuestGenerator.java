package com.aethra.service;

import com.aethra.entity.Hero;
import org.springframework.stereotype.Component;

/** Placeholder generator: always returns the same fixed quest, whatever the hero. */
@Component
public class StubQuestGenerator implements QuestGenerator {
    @Override
    public QuestTemplate generate(Hero hero) {
        return new QuestTemplate("Whispers of the Dungeon", "Aethra",
                "A quest the dungeon will one day write for you. Defeat 5 enemies.", null, 5, 25);
    }
}
