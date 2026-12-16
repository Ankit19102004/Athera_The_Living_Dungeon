// tests.cpp -- dependency-free unit tests for the combat engine.
// Build target: aethra_tests   (run with `ctest` or ./aethra_tests). Exit code 0 = all passed.
#include <cstdlib>
#include <iostream>
#include <string>

#include "engine.h"
#include "json.h"

using namespace aethra;

static int g_checks = 0, g_failed = 0;
#define CHECK(cond)                                                                   \
    do {                                                                              \
        ++g_checks;                                                                   \
        if (!(cond)) { ++g_failed; std::cerr << "  FAIL " << __FILE__ << ":" << __LINE__ << "  " #cond "\n"; } \
    } while (0)

// A big training dummy so nothing dies by accident.
static Character dummy(int hp = 1000) { return Character("Dummy", hp, hp); }

// ---- 1. damage is correct ---------------------------------------------------
static void testDamage() {
    std::cout << "damage is correct\n";
    Player hero("Warrior", HeroClass::Warrior);       // level 1 -> attack() == 0
    Character foe = dummy();
    Power* strike = hero.findActive("Power Strike");  // value 12 -> spread 3
    CHECK(strike != nullptr);

    Rng rng(7), replay(7);
    int expected = 12 + replay.nextInt(0, rollSpread(12)) + hero.attack();   // same draw, replayed
    TurnResult r = resolveTurn(hero, foe, *strike, rng);
    CHECK(r.success);
    CHECK(r.damage == expected);
    CHECK(r.damage >= 12 && r.damage <= 15);
    CHECK(r.defender_hp == 1000 - expected);
    CHECK(foe.hp() == r.defender_hp);
    CHECK(r.attacker_hp == hero.maxHp());

    // The attack() bonus of a higher level hero is added on top.
    Player vet("Warrior", HeroClass::Warrior, 5);     // attack() == 4
    Character foe2 = dummy();
    Rng a(7), b(7);
    int exp2 = 12 + b.nextInt(0, 3) + 4;
    CHECK(resolveTurn(vet, foe2, *vet.findActive("Power Strike"), a).damage == exp2);

    // Heal never exceeds max hp and reports the hp really restored.
    Player healer("Healer", HeroClass::Healer);
    healer.setHp(healer.maxHp() - 3);
    Rng h(1);
    TurnResult hr = resolveTurn(healer, foe, *healer.findActive("Heal"), h);
    CHECK(hr.heal == 3 && healer.hp() == healer.maxHp() && hr.damage == 0);

    // Damage cannot push hp below 0 and flags the kill.
    Character weak("Slime", 2, 10);
    Rng k(3);
    TurnResult kr = resolveTurn(hero, weak, *hero.findActive("Slash"), k);
    CHECK(weak.hp() == 0 && kr.defender_defeated && kr.defender_hp == 0);
}

// ---- 2. guard halves damage -------------------------------------------------
static void testGuard() {
    std::cout << "guard halves damage\n";
    Player hero("Warrior", HeroClass::Warrior);

    Character open = dummy(), guarded = dummy();
    guarded.setGuarding(true, 50);
    Rng r1(99), r2(99);
    TurnResult plain = resolveTurn(hero, open, *hero.findActive("Power Strike"), r1);
    Player hero2("Warrior", HeroClass::Warrior);
    TurnResult halved = resolveTurn(hero2, guarded, *hero2.findActive("Power Strike"), r2);
    CHECK(plain.damage >= 2);
    CHECK(halved.damage == plain.damage / 2);
    CHECK(halved.damage < plain.damage);

    // End-to-end: using the Guard power makes the NEXT hit against us half as strong.
    Player tank("Warrior", HeroClass::Warrior);
    Monster orc(EnemyType::Skeleton, 10);              // Bone Slash 4+5 = 9 (+1 attack)
    Rng g(5);
    CHECK(resolveTurn(tank, orc, *tank.findActive("Guard"), g).success);
    CHECK(tank.guarding());
    Rng m1(11), m2(11);
    int raw = 9 + m1.nextInt(0, rollSpread(9)) + orc.attack();
    TurnResult hit = resolveTurn(orc, tank, orc.power(), m2);
    CHECK(hit.damage == raw / 2);

    // The guard expires when the guarder acts again.
    CHECK(resolveTurn(tank, orc, *tank.findActive("Slash"), g).success);
    CHECK(!tank.guarding());
}

// ---- 3. cooldowns block a power --------------------------------------------
static void testCooldowns() {
    std::cout << "cooldowns block a power\n";
    Player hero("Warrior", HeroClass::Warrior);
    Character foe = dummy();
    Rng rng(1);
    Power* ps = hero.findActive("Power Strike");      // cooldown 2
    Power* slash = hero.findActive("Slash");          // cooldown 0

    CHECK(resolveTurn(hero, foe, *ps, rng).success);  // turn 1: used
    CHECK(ps->currentCooldown() == 2);

    int hpBefore = foe.hp();
    TurnResult blocked = resolveTurn(hero, foe, *ps, rng);   // still cooling
    CHECK(!blocked.success && blocked.damage == 0 && foe.hp() == hpBefore);
    CHECK(ps->currentCooldown() == 2);                // a refused attempt does not tick

    CHECK(resolveTurn(hero, foe, *slash, rng).success);      // turn 2 -> counter 1
    CHECK(ps->currentCooldown() == 1);
    CHECK(!resolveTurn(hero, foe, *ps, rng).success);
    CHECK(resolveTurn(hero, foe, *slash, rng).success);      // turn 3 -> counter 0
    CHECK(ps->ready());
    CHECK(resolveTurn(hero, foe, *ps, rng).success);         // usable again

    CHECK(slash->ready());                            // cooldown 0 is always ready
    passTurn(hero);                                   // skipping a turn also cools down
    CHECK(ps->currentCooldown() == 1);
}

// ---- 4. level-up replaces one power ----------------------------------------
static void testLevelUp() {
    std::cout << "level-up replaces one power\n";
    Player hero("Warrior", HeroClass::Warrior);
    CHECK(hero.level() == 1 && hero.activePowers().size() == 4);
    int hp0 = hero.maxHp();

    CHECK(hero.gainXp(99) == 0 && hero.level() == 1);
    CHECK(hero.gainXp(1) == 1);                       // 100 xp = level 2
    CHECK(hero.level() == 2 && hero.xp() == 0);
    CHECK(hero.maxHp() == hp0 + 10);
    CHECK(hero.pendingOffers().size() == 1);

    std::string offered = hero.pendingOffers()[0];    // first pool power not equipped
    CHECK(offered == "Shield Bash");
    CHECK(hero.activePowers()[1].name() == "Guard");  // slot 2 before

    bool threw = false;
    try { hero.learnPower("Earthquake", 2); } catch (const std::invalid_argument&) { threw = true; }
    CHECK(threw);                                     // not on offer
    threw = false;
    try { hero.learnPower(offered, 5); } catch (const std::invalid_argument&) { threw = true; }
    CHECK(threw);                                     // slot out of range

    std::string forgotten = hero.learnPower(offered, 2);
    CHECK(forgotten == "Guard");
    CHECK(hero.activePowers().size() == 4);           // still exactly 4 slots
    CHECK(hero.activePowers()[1].name() == "Shield Bash");
    CHECK(hero.activePowers()[0].name() == "Slash" && hero.activePowers()[2].name() == "Power Strike");
    CHECK(hero.findActive("Guard") == nullptr);
    CHECK(hero.pendingOffers().empty());

    CHECK(hero.gainXp(1000) >= 1);                    // multi-level jumps work
}

// ---- 5. same seed -> same result -------------------------------------------
static void testDeterminism() {
    std::cout << "same seed gives the same result\n";
    auto fight = [](std::uint64_t seed) {
        Player hero("Mage", HeroClass::Mage, 3);
        Monster foe(EnemyType::Demon, 12);
        Rng rng(seed);
        return autoBattle(hero, foe, rng);
    };
    BattleLog a = fight(42), b = fight(42), c = fight(43);
    CHECK(a.lines == b.lines);
    CHECK(a.turns == b.turns && a.player_hp == b.player_hp && a.monster_hp == b.monster_hp);
    CHECK(!a.lines.empty());
    CHECK(a.lines != c.lines);                        // a different seed changes the fight

    Rng x(2024), y(2024);
    bool same = true;
    for (int i = 0; i < 100; ++i) same = same && x.next() == y.next();
    CHECK(same);

    // Single-turn determinism through resolveTurn.
    Player p1("Rogue", HeroClass::Rogue), p2("Rogue", HeroClass::Rogue);
    Character d1 = dummy(), d2 = dummy();
    Rng r1(9), r2(9);
    CHECK(resolveTurn(p1, d1, *p1.findActive("Backstab"), r1).damage ==
          resolveTurn(p2, d2, *p2.findActive("Backstab"), r2).damage);
}

// ---- extras: catalogue, monsters, JSON --------------------------------------
static void testData() {
    std::cout << "catalogue, monsters and JSON\n";
    for (HeroClass c : {HeroClass::Warrior, HeroClass::Mage, HeroClass::Healer, HeroClass::Rogue}) {
        const auto& pool = classPool(c);
        CHECK(pool.size() == 8);
        bool dmg = false, support = false, cdOk = true;
        for (const Power& p : pool) {
            dmg = dmg || p.type() == PowerType::Damage;
            support = support || p.type() != PowerType::Damage;
            cdOk = cdOk && p.cooldown() >= 0 && p.cooldown() <= 4;
        }
        CHECK(dmg && support && cdOk);
    }
    CHECK(enemyTypeForFloor(1) == EnemyType::Slime && enemyTypeForFloor(2) == EnemyType::Skeleton);
    CHECK(enemyTypeForFloor(11) == EnemyType::Demon && enemyTypeForFloor(20) == EnemyType::Demon);
    CHECK(enemyTypeForFloor(21) == EnemyType::Dragon && enemyTypeForFloor(99) == EnemyType::Dragon);
    CHECK(enemyTypeForFloor(100) == EnemyType::Boss);
    CHECK(Monster::forFloor(30).maxHp() > Monster::forFloor(25).maxHp());      // scales with floor
    CHECK(Monster::forFloor(30).power().value() > Monster::forFloor(22).power().value());
    CHECK(Monster::forFloor(5).maxHp() == 12 + 4 * 5);

    {   // a monster's power can be replaced (boss moves come from the database)
        Monster boss(EnemyType::Boss, 100, "Hollow King");
        boss.setPower(Power("Hollow Gaze", PowerType::Damage, 30, 0));
        CHECK(boss.power().name() == "Hollow Gaze" && boss.power().value() == 30);
    }

    Json j = Json::parse(R"({"a":[1,2.5,"x\nA"],"b":{"c":true,"d":null}})");
    CHECK(j.find("a")->items().size() == 3);
    CHECK(j.find("a")->items()[2].asString() == "x\nA");
    CHECK(j.dump() == R"({"a":[1,2.5,"x\nA"],"b":{"c":true,"d":null}})");
}

int main() {
    testDamage();
    testGuard();
    testCooldowns();
    testLevelUp();
    testDeterminism();
    testData();
    std::cout << (g_checks - g_failed) << "/" << g_checks << " checks passed\n";
    return g_failed == 0 ? EXIT_SUCCESS : EXIT_FAILURE;
}
