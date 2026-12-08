// power.h -- Power, plus the built-in catalogue of hero powers.
//
// The catalogue below MUST match db/seed.sql (same names, types, values, cooldowns).
#pragma once

#include <algorithm>
#include <cctype>
#include <optional>
#include <string>
#include <vector>

namespace aethra {

enum class PowerType { Damage, Heal, Guard };
enum class HeroClass { Warrior, Mage, Healer, Rogue };

inline std::string toLower(std::string s) {
    std::transform(s.begin(), s.end(), s.begin(),
                   [](unsigned char c) { return static_cast<char>(std::tolower(c)); });
    return s;
}
inline bool iequals(const std::string& a, const std::string& b) { return toLower(a) == toLower(b); }

inline std::string toString(PowerType t) {
    switch (t) {
        case PowerType::Damage: return "damage";
        case PowerType::Heal:   return "heal";
        case PowerType::Guard:  return "guard";
    }
    return "damage";
}
inline std::string toString(HeroClass c) {
    switch (c) {
        case HeroClass::Warrior: return "Warrior";
        case HeroClass::Mage:    return "Mage";
        case HeroClass::Healer:  return "Healer";
        case HeroClass::Rogue:   return "Rogue";
    }
    return "Warrior";
}
inline std::optional<HeroClass> parseHeroClass(const std::string& s) {
    for (HeroClass c : {HeroClass::Warrior, HeroClass::Mage, HeroClass::Healer, HeroClass::Rogue})
        if (iequals(s, toString(c))) return c;
    return std::nullopt;
}

// -----------------------------------------------------------------------------
// Power: one ability a character can use.
//   type     damage -> `value` is base damage
//            heal   -> `value` is base HP restored
//            guard  -> `value` is the % of the next incoming hit that is blocked
//                      (50 = "halves incoming damage")
//   cooldown number of the owner's turns during which the power is unusable
//            after it has been used (0 = usable every turn).
//   current_cooldown  the live counter: 0 means ready.
// Cooldown life-cycle: use() -> trigger() sets counter = cooldown;
// at the end of each of the owner's later turns tick() lowers it by one.
// -----------------------------------------------------------------------------
class Power {
public:
    Power(std::string name, PowerType type, int value, int cooldown)
        : name_(std::move(name)), type_(type), value_(value), cooldown_(cooldown) {}

    const std::string& name() const { return name_; }
    PowerType type() const { return type_; }
    int value() const { return value_; }
    int cooldown() const { return cooldown_; }
    int currentCooldown() const { return current_cooldown_; }

    bool ready() const { return current_cooldown_ == 0; }
    void trigger() { current_cooldown_ = cooldown_; }                    // just used
    void tick() { if (current_cooldown_ > 0) --current_cooldown_; }      // one turn passed
    void setCurrentCooldown(int n) { current_cooldown_ = std::max(0, std::min(n, cooldown_)); }

private:
    std::string name_;
    PowerType type_;
    int value_;
    int cooldown_;
    int current_cooldown_ = 0;
};

// -----------------------------------------------------------------------------
// Catalogue: the 8-power pool of each class. The first four of every pool are
// the default active slots of a brand-new hero.
// -----------------------------------------------------------------------------
inline const std::vector<Power>& classPool(HeroClass c) {
    using T = PowerType;
    static const std::vector<Power> warrior = {
        {"Slash", T::Damage, 7, 0},        {"Guard", T::Guard, 50, 1},
        {"Power Strike", T::Damage, 12, 2},{"Whirlwind", T::Damage, 9, 2},
        {"Shield Bash", T::Damage, 8, 1},  {"Iron Skin", T::Guard, 75, 3},
        {"Berserk", T::Damage, 18, 4},     {"Earthquake", T::Damage, 15, 3}};
    static const std::vector<Power> mage = {
        {"Magic Missile", T::Damage, 6, 0},  {"Fireball", T::Damage, 14, 2},
        {"Frost Lance", T::Damage, 10, 1},   {"Lightning Bolt", T::Damage, 12, 2},
        {"Arcane Shield", T::Guard, 50, 2},  {"Mana Drain", T::Heal, 8, 2},
        {"Meteor", T::Damage, 22, 4},        {"Chain Lightning", T::Damage, 16, 3}};
    static const std::vector<Power> healer = {
        {"Smite", T::Damage, 5, 0},          {"Heal", T::Heal, 12, 1},
        {"Holy Light", T::Damage, 9, 1},     {"Divine Shield", T::Guard, 50, 2},
        {"Renew", T::Heal, 8, 0},            {"Greater Heal", T::Heal, 25, 3},
        {"Radiance", T::Damage, 12, 2},      {"Sanctuary", T::Guard, 75, 4}};
    static const std::vector<Power> rogue = {
        {"Stab", T::Damage, 6, 0},           {"Backstab", T::Damage, 13, 2},
        {"Poison Dart", T::Damage, 8, 1},    {"Evade", T::Guard, 75, 3},
        {"Smoke Bomb", T::Guard, 50, 2},     {"Bandage", T::Heal, 10, 2},
        {"Fan of Knives", T::Damage, 11, 2}, {"Assassinate", T::Damage, 20, 4}};
    switch (c) {
        case HeroClass::Warrior: return warrior;
        case HeroClass::Mage:    return mage;
        case HeroClass::Healer:  return healer;
        case HeroClass::Rogue:   return rogue;
    }
    return warrior;
}

// Look a power up by (case-insensitive) name inside one class pool.
inline std::optional<Power> findInPool(HeroClass c, const std::string& name) {
    for (const Power& p : classPool(c))
        if (iequals(p.name(), name)) return p;
    return std::nullopt;
}

}  // namespace aethra
