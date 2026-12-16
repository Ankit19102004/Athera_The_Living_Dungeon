// monster.h -- Monster: the enemies of the dungeon, scaled by floor.
//
// The formulas here MUST match the dungeon_floors rows generated in db/seed.sql.
#pragma once

#include <optional>
#include <string>
#include <vector>

#include "character.h"
#include "power.h"

namespace aethra {

enum class EnemyType { Slime, Skeleton, Demon, Dragon, Boss };

inline std::string toString(EnemyType t) {
    switch (t) {
        case EnemyType::Slime:    return "slime";
        case EnemyType::Skeleton: return "skeleton";
        case EnemyType::Demon:    return "demon";
        case EnemyType::Dragon:   return "dragon";
        case EnemyType::Boss:     return "boss";
    }
    return "slime";
}
inline std::optional<EnemyType> parseEnemyType(const std::string& s) {
    for (EnemyType t : {EnemyType::Slime, EnemyType::Skeleton, EnemyType::Demon,
                        EnemyType::Dragon, EnemyType::Boss})
        if (iequals(s, toString(t))) return t;
    return std::nullopt;
}

// Which enemy lives on a floor: 1-10 slimes (odd) / skeletons (even), 11-20 demons,
// 21-99 dragons, 100 the boss.
inline EnemyType enemyTypeForFloor(int floor) {
    if (floor <= 10) return floor % 2 == 1 ? EnemyType::Slime : EnemyType::Skeleton;
    if (floor <= 20) return EnemyType::Demon;
    if (floor <= 99) return EnemyType::Dragon;
    return EnemyType::Boss;
}

// -----------------------------------------------------------------------------
// Monster
//   enemy type + one power + the floor it lives on. All stats scale with floor:
//     slime    hp 12+4f  Splash        3+f/2      skeleton hp 15+4f  Bone Slash 4+f/2
//     demon    hp 40+6f  Hellfire      8+f/2      dragon   hp 80+8f  Dragon Breath 10+3f/5
//     boss     hp 5000   Dungeon Wrath 60         (special enemy; its fight is not built yet)
//   Rewards: xp 5+3f, coins 2+2f (boss: 1000/1000). attack() = floor/10 extra damage.
// -----------------------------------------------------------------------------
class Monster : public Character {
public:
    Monster(EnemyType type, int floor, std::string name = "")
        : Character(name.empty() ? defaultName(type) : std::move(name), 1, 1),
          type_(type), floor_(std::max(1, std::min(100, floor))), power_(makePower(type, floor_)) {
        setMaxHp(hpFor(type, floor_));
        setHp(maxHp());
    }

    // Convenience: the monster that lives on `floor`.
    static Monster forFloor(int floor) { return Monster(enemyTypeForFloor(floor), floor); }

    int attack() const override { return floor_ / 10; }
    std::vector<Power*> powers() override { return {&power_}; }

    EnemyType type() const { return type_; }
    int floor() const { return floor_; }
    Power& power() { return power_; }
    // Replaces the monster's power (used for boss moves whose name/value come from the database).
    void setPower(Power p) { power_ = std::move(p); }
    int xpReward() const { return type_ == EnemyType::Boss ? 1000 : 5 + 3 * floor_; }
    int coinReward() const { return type_ == EnemyType::Boss ? 1000 : 2 + 2 * floor_; }

    static int hpFor(EnemyType t, int f) {
        switch (t) {
            case EnemyType::Slime:    return 12 + 4 * f;
            case EnemyType::Skeleton: return 15 + 4 * f;
            case EnemyType::Demon:    return 40 + 6 * f;
            case EnemyType::Dragon:   return 80 + 8 * f;
            case EnemyType::Boss:     return 5000;
        }
        return 10;
    }

private:
    static std::string defaultName(EnemyType t) {
        switch (t) {
            case EnemyType::Slime:    return "Slime";
            case EnemyType::Skeleton: return "Skeleton";
            case EnemyType::Demon:    return "Demon";
            case EnemyType::Dragon:   return "Dragon";
            case EnemyType::Boss:     return "Aethra, the Living Dungeon";
        }
        return "Monster";
    }
    static Power makePower(EnemyType t, int f) {
        switch (t) {
            case EnemyType::Slime:    return {"Splash", PowerType::Damage, 3 + f / 2, 0};
            case EnemyType::Skeleton: return {"Bone Slash", PowerType::Damage, 4 + f / 2, 0};
            case EnemyType::Demon:    return {"Hellfire", PowerType::Damage, 8 + f / 2, 0};
            case EnemyType::Dragon:   return {"Dragon Breath", PowerType::Damage, 10 + (3 * f) / 5, 0};
            case EnemyType::Boss:     return {"Dungeon Wrath", PowerType::Damage, 60, 0};
        }
        return {"Strike", PowerType::Damage, 1, 0};
    }

    EnemyType type_;
    int floor_;
    Power power_;
};

}  // namespace aethra
