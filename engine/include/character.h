// character.h -- Character: the base class of everything that can fight.
#pragma once

#include <algorithm>
#include <string>
#include <vector>

#include "power.h"

namespace aethra {

// -----------------------------------------------------------------------------
// Character
//   Holds what every combatant has: name, hp, max_hp and the `guarding` flag.
//   * attack()   virtual: flat bonus added to the damage of every damage power.
//                The base class has none; Player and Monster override it.
//   * powers()   virtual: pointers to the powers this character owns, so the
//                engine can tick their cooldowns. Base class owns none.
//   Guarding: when a Guard power is used the character is `guarding` until the
//   start of its own next turn, so the opponent's next hit is reduced by
//   guardPercent() (50 -> halved).
// -----------------------------------------------------------------------------
class Character {
public:
    Character(std::string name, int hp, int max_hp)
        : name_(std::move(name)), max_hp_(std::max(1, max_hp)), hp_(clampHp(hp)) {}
    virtual ~Character() = default;

    virtual int attack() const { return 0; }
    virtual std::vector<Power*> powers() { return {}; }

    const std::string& name() const { return name_; }
    int hp() const { return hp_; }
    int maxHp() const { return max_hp_; }
    bool alive() const { return hp_ > 0; }
    bool guarding() const { return guarding_; }
    int guardPercent() const { return guard_percent_; }

    void setHp(int hp) { hp_ = clampHp(hp); }
    void setMaxHp(int max_hp) { max_hp_ = std::max(1, max_hp); hp_ = clampHp(hp_); }
    void setGuarding(bool on, int percent = 50) {
        guarding_ = on;
        guard_percent_ = std::max(0, std::min(100, percent));
    }

    // Subtracts `amount` hp (never below 0).
    void takeDamage(int amount) { hp_ = clampHp(hp_ - std::max(0, amount)); }
    // Restores up to `amount` hp (never above max_hp); returns the hp really restored.
    int heal(int amount) {
        int before = hp_;
        hp_ = clampHp(hp_ + std::max(0, amount));
        return hp_ - before;
    }

private:
    int clampHp(int v) const { return std::max(0, std::min(v, max_hp_)); }

    std::string name_;
    int max_hp_;
    int hp_;
    bool guarding_ = false;
    int guard_percent_ = 50;
};

}  // namespace aethra
