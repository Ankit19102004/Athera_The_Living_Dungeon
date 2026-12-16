// main.cpp -- command line front-end: one JSON object in (stdin), one JSON object out (stdout).
//
//   echo '{"attacker":{"name":"Warrior","hp":40,"power":"Slash"},
//          "defender":{"name":"Slime","hp":15},"seed":42}' | ./aethra
//
// Combatant fields (all optional except name/hp):
//   name, hp, max_hp, guarding(bool)
//   "class": Warrior|Mage|Healer|Rogue   -> a Player (defaults to `name` if that is a class name)
//            level (default 1), powers: [4 names] (default: first 4 of the class pool),
//            cooldowns: {"Power Strike": 2}
//   "type":  slime|skeleton|demon|dragon|boss -> a Monster (defaults to `name`), floor (default 1)
//            optional power override: "power":"Hollow Gaze","power_value":30[,"power_type":"damage"]
//   anything else -> a plain Character with no powers (a training dummy)
// attacker.power names the power to use (a monster defaults to its own power).
// On any error the program prints {"error":"..."} and exits with status 1.
#include <iostream>
#include <iterator>
#include <memory>
#include <stdexcept>
#include <string>

#include "engine.h"
#include "json.h"

using namespace aethra;

namespace {

std::unique_ptr<Character> buildCombatant(const Json& o) {
    if (!o.isObject()) throw std::runtime_error("attacker/defender must be JSON objects");
    std::string name = o.getString("name");
    if (name.empty()) throw std::runtime_error("every combatant needs a \"name\"");
    bool has_hp = o.has("hp");
    int hp = static_cast<int>(o.getInt("hp", 1));

    std::unique_ptr<Character> c;
    if (auto cls = parseHeroClass(o.getString("class", name))) {
        auto p = std::make_unique<Player>(name, *cls, static_cast<int>(o.getInt("level", 1)));
        if (o.has("powers")) {
            std::vector<std::string> names;
            for (const Json& j : o.find("powers")->items()) names.push_back(j.asString());
            p->setActivePowers(names);
        }
        if (const Json* cds = o.find("cooldowns")) {
            for (size_t i = 0; i < cds->keys().size(); ++i) {
                Power* pw = p->findActive(cds->keys()[i]);
                if (!pw) throw std::runtime_error("cooldowns: '" + cds->keys()[i] + "' is not an active power");
                pw->setCurrentCooldown(static_cast<int>(std::llround(cds->items()[i].asNumber())));
            }
        }
        c = std::move(p);
    } else if (auto et = parseEnemyType(o.getString("type", name))) {
        auto m = std::make_unique<Monster>(*et, static_cast<int>(o.getInt("floor", 1)), name);
        // Optional power override (boss moves live in the database): power + power_value [+ power_type].
        if (o.has("power") && o.has("power_value")) {
            std::string t = toLower(o.getString("power_type", "damage"));
            PowerType pt = t == "heal" ? PowerType::Heal : t == "guard" ? PowerType::Guard : PowerType::Damage;
            m->setPower(Power(o.getString("power"), pt, static_cast<int>(o.getInt("power_value")), 0));
        }
        c = std::move(m);
    } else {
        c = std::make_unique<Character>(name, hp, std::max(hp, 1));
    }

    if (o.has("max_hp")) c->setMaxHp(static_cast<int>(o.getInt("max_hp")));
    else if (has_hp && hp > c->maxHp()) c->setMaxHp(hp);
    if (has_hp) c->setHp(hp);
    if (o.getBool("guarding")) c->setGuarding(true, static_cast<int>(o.getInt("guard_percent", 50)));
    return c;
}

Power& pickPower(Character& attacker, const Json& attackerJson) {
    std::string wanted = attackerJson.getString("power");
    std::vector<Power*> owned = attacker.powers();
    if (wanted.empty()) {
        if (owned.size() == 1) return *owned[0];            // a monster has just one power
        throw std::runtime_error("attacker needs a \"power\"");
    }
    for (Power* p : owned)
        if (iequals(p->name(), wanted)) return *p;
    throw std::runtime_error("attacker does not have an active power named '" + wanted + "'");
}

}  // namespace

int main() {
    try {
        std::string text((std::istreambuf_iterator<char>(std::cin)), std::istreambuf_iterator<char>());
        Json in = Json::parse(text);
        if (!in.isObject() || !in.has("attacker") || !in.has("defender"))
            throw std::runtime_error("input must be an object with \"attacker\" and \"defender\"");

        std::unique_ptr<Character> attacker = buildCombatant(*in.find("attacker"));
        std::unique_ptr<Character> defender = buildCombatant(*in.find("defender"));
        Power& power = pickPower(*attacker, *in.find("attacker"));
        Rng rng(static_cast<std::uint64_t>(in.getInt("seed", 0)));

        TurnResult r = resolveTurn(*attacker, *defender, power, rng);

        Json out = Json::object();
        out.set("damage", Json::number(r.damage))
           .set("heal", Json::number(r.heal))
           .set("attacker_hp", Json::number(r.attacker_hp))
           .set("defender_hp", Json::number(r.defender_hp))
           .set("summary", Json::string(r.summary))
           .set("success", Json::boolean(r.success))
           .set("defender_defeated", Json::boolean(r.defender_defeated));
        std::cout << out.dump() << "\n";
        return 0;
    } catch (const std::exception& e) {
        Json err = Json::object();
        err.set("error", Json::string(e.what()));
        std::cout << err.dump() << "\n";
        return 1;
    }
}
