// engine.h -- the combat engine: seeded RNG, resolveTurn(), and a small auto-battle.
#pragma once

#include <cstdint>
#include <string>
#include <vector>

#include "character.h"
#include "monster.h"
#include "player.h"
#include "power.h"

namespace aethra {

// -----------------------------------------------------------------------------
// Rng: tiny SplitMix64 generator. Written by hand (instead of std::mt19937 +
// std::uniform_int_distribution) because the standard distributions are NOT
// guaranteed to give identical numbers on different compilers; this does.
// Same seed -> same sequence on every platform.
// -----------------------------------------------------------------------------
class Rng {
public:
    explicit Rng(std::uint64_t seed) : state_(seed) {}
    std::uint64_t next() {
        std::uint64_t z = (state_ += 0x9E3779B97F4A7C15ULL);
        z = (z ^ (z >> 30)) * 0xBF58476D1CE4E5B9ULL;
        z = (z ^ (z >> 27)) * 0x94D049BB133111EBULL;
        return z ^ (z >> 31);
    }
    // Uniform-ish integer in [lo, hi] (inclusive).
    int nextInt(int lo, int hi) {
        if (hi <= lo) return lo;
        return lo + static_cast<int>(next() % static_cast<std::uint64_t>(hi - lo + 1));
    }

private:
    std::uint64_t state_;
};

// -----------------------------------------------------------------------------
// TurnResult: everything a caller needs to know about one resolved turn.
// -----------------------------------------------------------------------------
struct TurnResult {
    bool success = true;            // false: the power was on cooldown, nothing happened
    int damage = 0;                 // damage dealt to the defender (after guard)
    int heal = 0;                   // hp the attacker really recovered
    int attacker_hp = 0;            // hp after the turn
    int defender_hp = 0;
    bool defender_defeated = false;
    std::string summary;            // human readable text
};

// Spread of the random bonus for a power value: damage = value + [0, spread] + attack().
inline int rollSpread(int value) { return std::max(1, value / 4); }

// Applies `chosen` (a power owned by `attacker`) against `defender`.
//  * on cooldown      -> success=false, no state changes at all (turn not consumed)
//  * Damage           -> value + rng[0..spread] + attacker.attack(); a guarding defender
//                        takes (100-guardPercent)% (50% = halved, minimum 1)
//  * Heal             -> value + rng[0..spread], capped at max_hp
//  * Guard            -> attacker starts guarding (until its own next turn)
//  After a successful use the power's cooldown starts and every other power of the
//  attacker cools down by one turn. The attacker's old guard expires first.
TurnResult resolveTurn(Character& attacker, Character& defender, Power& chosen, Rng& rng);

// Lets `c` skip a turn: its guard expires and all its cooldowns tick.
void passTurn(Character& c);

// One line per turn of an automatic battle (used by tests and for balancing).
struct BattleLog {
    std::vector<std::string> lines;
    int turns = 0;
    bool player_won = false;
    int player_hp = 0;
    int monster_hp = 0;
};

// Simple scripted fight: the hero heals when below 40% hp, otherwise uses the
// strongest ready damage power; the monster always uses its power. Fully
// deterministic for a given seed.
BattleLog autoBattle(Player& player, Monster& monster, Rng& rng, int max_rounds = 200);

}  // namespace aethra
