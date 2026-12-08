package com.aethra.dto;

import java.util.List;

/**
 * A hero with its 4 active powers. `powersToLearn` is the number of unspent level-ups;
 * while it is above 0, `learnablePowers` lists the class powers that can be learned.
 */
public record HeroResponse(
        Long id, String name, String gender, String heroClass,
        int level, int xp, int xpToNextLevel, int hp, int maxHp, int coins, int currentFloor,
        int powersToLearn, List<PowerView> activePowers, List<String> learnablePowers) {
}
