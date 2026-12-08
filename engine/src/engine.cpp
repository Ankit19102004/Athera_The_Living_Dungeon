// engine.cpp -- implementation of resolveTurn() and the auto-battle helper.
#include "engine.h"

#include <algorithm>

namespace aethra {
namespace {

// Flavour verb for the summary line ("Warrior slashes Slime for 7.").
std::string verbFor(const std::string& power) {
    if (power == "Slash") return "slashes";
    if (power == "Stab") return "stabs";
    if (power == "Backstab") return "backstabs";
    if (power == "Smite") return "smites";
    if (power == "Power Strike") return "strikes";
    return "";
}

void tickOthers(Character& c, const Power& used) {
    for (Power* p : c.powers())
        if (p != &used) p->tick();
}

}  // namespace

TurnResult resolveTurn(Character& attacker, Character& defender, Power& chosen, Rng& rng) {
    TurnResult r;

    // 1. A power on cooldown cannot be used: no effect, no RNG draw, no state change.
    if (!chosen.ready()) {
        r.success = false;
        r.attacker_hp = attacker.hp();
        r.defender_hp = defender.hp();
        r.summary = attacker.name() + " cannot use " + chosen.name() + " yet (" +
                    std::to_string(chosen.currentCooldown()) + " turn(s) of cooldown left).";
        return r;
    }

    // 2. The attacker's guard from its previous turn ends now.
    attacker.setGuarding(false);

    // 3. Apply the power.
    switch (chosen.type()) {
        case PowerType::Damage: {
            int raw = chosen.value() + rng.nextInt(0, rollSpread(chosen.value())) + attacker.attack();
            raw = std::max(0, raw);
            int dealt = raw;
            bool blocked = false;
            if (defender.guarding() && raw > 0) {
                dealt = std::max(1, raw * (100 - defender.guardPercent()) / 100);  // guard halves (50%)
                blocked = true;
            }
            defender.takeDamage(dealt);
            r.damage = dealt;
            std::string verb = verbFor(chosen.name());
            if (verb.empty())
                r.summary = attacker.name() + " uses " + chosen.name() + " on " + defender.name() +
                            " for " + std::to_string(dealt) + ".";
            else
                r.summary = attacker.name() + " " + verb + " " + defender.name() + " for " +
                            std::to_string(dealt) + ".";
            if (blocked) r.summary += " (guarded)";
            break;
        }
        case PowerType::Heal: {
            int amount = chosen.value() + rng.nextInt(0, rollSpread(chosen.value()));
            r.heal = attacker.heal(amount);
            r.summary = attacker.name() + " uses " + chosen.name() + " and heals " +
                        std::to_string(r.heal) + " hp.";
            break;
        }
        case PowerType::Guard: {
            attacker.setGuarding(true, chosen.value());
            r.summary = attacker.name() + " uses " + chosen.name() + " and braces for the next hit.";
            break;
        }
    }

    // 4. Cooldowns: the used power starts cooling, all the others advance one turn.
    chosen.trigger();
    tickOthers(attacker, chosen);

    r.success = true;
    r.attacker_hp = attacker.hp();
    r.defender_hp = defender.hp();
    r.defender_defeated = !defender.alive();
    if (r.defender_defeated) r.summary += " " + defender.name() + " is defeated!";
    return r;
}

void passTurn(Character& c) {
    c.setGuarding(false);
    for (Power* p : c.powers()) p->tick();
}

BattleLog autoBattle(Player& player, Monster& monster, Rng& rng, int max_rounds) {
    BattleLog log;
    for (int round = 1; round <= max_rounds && player.alive() && monster.alive(); ++round) {
        ++log.turns;

        // --- hero ---
        Power* pick = nullptr;
        bool low = player.hp() * 100 < player.maxHp() * 40;
        for (Power* p : player.powers()) {
            if (!p->ready()) continue;
            if (low && p->type() == PowerType::Heal) { pick = p; break; }
        }
        if (!pick) {
            for (Power* p : player.powers()) {
                if (!p->ready() || p->type() != PowerType::Damage) continue;
                if (!pick || p->value() > pick->value()) pick = p;
            }
        }
        if (pick) {
            log.lines.push_back(resolveTurn(player, monster, *pick, rng).summary);
        } else {
            passTurn(player);
            log.lines.push_back(player.name() + " waits for powers to recharge.");
        }
        if (!monster.alive()) break;

        // --- monster ---
        Power& mp = monster.power();
        if (mp.ready()) log.lines.push_back(resolveTurn(monster, player, mp, rng).summary);
        else { passTurn(monster); log.lines.push_back(monster.name() + " waits."); }
    }
    log.player_won = player.alive() && !monster.alive();
    log.player_hp = player.hp();
    log.monster_hp = monster.hp();
    return log;
}

}  // namespace aethra
