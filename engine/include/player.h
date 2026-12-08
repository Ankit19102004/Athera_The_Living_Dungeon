// player.h -- Player: a hero controlled by the human.
#pragma once

#include <stdexcept>
#include <string>
#include <vector>

#include "character.h"
#include "power.h"

namespace aethra {

// -----------------------------------------------------------------------------
// Player
//   class, level, xp, coins and exactly 4 active power slots (slot 1..4).
//   * max_hp = baseHp(class) + 10 per level above 1 (matches the `classes` table).
//   * attack() bonus = level - 1 (a level-1 hero adds nothing).
//   * xp needed for the next level = 100 * level.
//   * Every level-up queues ONE new power from the class pool as an "offer".
//     Since only 4 slots exist the player must forget one active power to learn
//     it: learnPower(newName, forgetSlot).
// -----------------------------------------------------------------------------
class Player : public Character {
public:
    static constexpr int kSlots = 4;
    static constexpr int kHpPerLevel = 10;

    static int baseHp(HeroClass c) {
        switch (c) {
            case HeroClass::Warrior: return 60;
            case HeroClass::Mage:    return 40;
            case HeroClass::Healer:  return 50;
            case HeroClass::Rogue:   return 45;
        }
        return 50;
    }

    Player(std::string name, HeroClass cls, int level = 1)
        : Character(std::move(name), 1, 1), class_(cls), level_(std::max(1, level)) {
        int mhp = baseHp(cls) + kHpPerLevel * (level_ - 1);
        setMaxHp(mhp);
        setHp(mhp);
        const auto& pool = classPool(cls);
        slots_.assign(pool.begin(), pool.begin() + kSlots);   // default loadout
    }

    int attack() const override { return level_ - 1; }
    std::vector<Power*> powers() override {
        std::vector<Power*> v;
        for (Power& p : slots_) v.push_back(&p);
        return v;
    }

    HeroClass heroClass() const { return class_; }
    int level() const { return level_; }
    int xp() const { return xp_; }
    int coins() const { return coins_; }
    void addCoins(int c) { coins_ = std::max(0, coins_ + c); }
    void setXp(int xp) { xp_ = std::max(0, xp); }
    int xpToNext() const { return 100 * level_; }

    // The 4 active powers, slot 1 first.
    const std::vector<Power>& activePowers() const { return slots_; }
    Power* findActive(const std::string& name) {
        for (Power& p : slots_) if (iequals(p.name(), name)) return &p;
        return nullptr;
    }

    // Replace the whole loadout (4 distinct powers from the class pool).
    void setActivePowers(const std::vector<std::string>& names) {
        if (static_cast<int>(names.size()) != kSlots)
            throw std::invalid_argument("exactly 4 active powers are required");
        std::vector<Power> next;
        for (const std::string& n : names) {
            auto p = findInPool(class_, n);
            if (!p) throw std::invalid_argument("power '" + n + "' is not in the " + toString(class_) + " pool");
            for (const Power& q : next)
                if (iequals(q.name(), p->name())) throw std::invalid_argument("duplicate power '" + n + "'");
            next.push_back(*p);
        }
        slots_ = std::move(next);
    }

    // Adds xp and levels up as often as needed; returns the number of levels gained.
    int gainXp(int amount) {
        xp_ += std::max(0, amount);
        int gained = 0;
        while (xp_ >= xpToNext()) {
            xp_ -= xpToNext();
            levelUp();
            ++gained;
        }
        return gained;
    }

    // Names of powers the player may still learn (one per level gained).
    const std::vector<std::string>& pendingOffers() const { return pending_; }

    // Learn `newName` (must be a pending offer) in place of the power in
    // `forgetSlot` (1..4). Returns the name of the forgotten power.
    std::string learnPower(const std::string& newName, int forgetSlot) {
        if (forgetSlot < 1 || forgetSlot > kSlots) throw std::invalid_argument("slot must be 1..4");
        auto it = std::find_if(pending_.begin(), pending_.end(),
                               [&](const std::string& n) { return iequals(n, newName); });
        if (it == pending_.end()) throw std::invalid_argument("'" + newName + "' is not on offer");
        Power fresh = *findInPool(class_, newName);
        std::string forgotten = slots_[forgetSlot - 1].name();
        slots_[forgetSlot - 1] = fresh;
        pending_.erase(it);
        return forgotten;
    }

private:
    void levelUp() {
        ++level_;
        setMaxHp(maxHp() + kHpPerLevel);
        setHp(hp() + kHpPerLevel);
        // Offer the first pool power that is neither equipped nor already offered.
        for (const Power& p : classPool(class_)) {
            bool equipped = false, offered = false;
            for (const Power& s : slots_) if (s.name() == p.name()) equipped = true;
            for (const std::string& n : pending_) if (n == p.name()) offered = true;
            if (!equipped && !offered) { pending_.push_back(p.name()); break; }
        }
    }

    HeroClass class_;
    int level_;
    int xp_ = 0;
    int coins_ = 0;
    std::vector<Power> slots_;
    std::vector<std::string> pending_;
};

}  // namespace aethra
