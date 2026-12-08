package com.aethra.service;

import com.aethra.entity.Hero;
import org.springframework.stereotype.Service;

/**
 * Experience and level-up rules (same numbers as the C++ engine's Player class):
 * a hero needs 100 x level xp to reach the next level; each level gives +10 max hp
 * (and +10 hp) and one new power to learn.
 */
@Service
public class ProgressionService {
    public static final int HP_PER_LEVEL = 10;

    public int xpToNext(int level) { return 100 * level; }

    /** Adds xp to the hero, levels up as often as needed and returns the number of levels gained. */
    public int applyXp(Hero hero, int xp) {
        hero.setXp(hero.getXp() + Math.max(0, xp));
        int gained = 0;
        while (hero.getXp() >= xpToNext(hero.getLevel())) {
            hero.setXp(hero.getXp() - xpToNext(hero.getLevel()));
            hero.setLevel(hero.getLevel() + 1);
            hero.setMaxHp(hero.getMaxHp() + HP_PER_LEVEL);
            hero.setHp(Math.min(hero.getMaxHp(), hero.getHp() + HP_PER_LEVEL));
            hero.setPendingPowerPicks(hero.getPendingPowerPicks() + 1);   // one new power to learn
            gained++;
        }
        return gained;
    }
}
