package com.aethra.service;

import com.aethra.entity.Hero;

/** Invents quests for a hero. Only a stub exists for now; a smarter generator can replace it later. */
public interface QuestGenerator {
    QuestTemplate generate(Hero hero);
}
