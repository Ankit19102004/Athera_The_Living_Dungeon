package com.aethra.service;

import com.aethra.dto.CreateHeroRequest;
import com.aethra.dto.FloorResponse;
import com.aethra.dto.HeroResponse;
import com.aethra.dto.LearnPowerRequest;
import com.aethra.dto.PowerView;
import com.aethra.entity.ClassDef;
import com.aethra.entity.DungeonFloor;
import com.aethra.entity.Hero;
import com.aethra.entity.HeroPower;
import com.aethra.entity.Power;
import com.aethra.error.BadRequestException;
import com.aethra.error.ConflictException;
import com.aethra.error.NotFoundException;
import com.aethra.repository.ClassDefRepository;
import com.aethra.repository.ClassPowerRepository;
import com.aethra.repository.DungeonFloorRepository;
import com.aethra.repository.HeroPowerRepository;
import com.aethra.repository.HeroRepository;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Game rules for heroes: creating one, reading it, looking at its floor and learning powers. */
@Service
public class HeroService {
    private static final int SLOTS = 4;

    private final HeroRepository heroes;
    private final ClassDefRepository classes;
    private final ClassPowerRepository classPowers;
    private final HeroPowerRepository heroPowers;
    private final DungeonFloorRepository floors;
    private final ProgressionService progression;

    public HeroService(HeroRepository heroes, ClassDefRepository classes, ClassPowerRepository classPowers,
                       HeroPowerRepository heroPowers, DungeonFloorRepository floors, ProgressionService progression) {
        this.heroes = heroes; this.classes = classes; this.classPowers = classPowers;
        this.heroPowers = heroPowers; this.floors = floors; this.progression = progression;
    }

    /** Creates a level-1 hero on floor 1 with the first 4 powers of its class pool in slots 1-4. */
    @Transactional
    public HeroResponse createHero(CreateHeroRequest req) {
        String name = req.name().trim();
        if (name.isEmpty() || name.length() > 40)
            throw new BadRequestException("VALIDATION_ERROR", "name must be between 1 and 40 characters");
        String gender = req.gender().toLowerCase(Locale.ROOT);
        ClassDef cls = classes.findByNameIgnoreCase(req.heroClass())
                .orElseThrow(() -> new BadRequestException("VALIDATION_ERROR", "Unknown class: " + req.heroClass()));

        List<Power> pool = classPowers.findPoolByClassId(cls.getId());
        if (pool.size() < SLOTS)
            throw new IllegalStateException("Class " + cls.getName() + " has fewer than 4 powers in the database");

        Hero hero = heroes.save(new Hero(name, gender, cls));      // max_hp = class base hp, floor 1, 0 coins
        for (int i = 0; i < SLOTS; i++)
            heroPowers.save(new HeroPower(hero.getId(), i + 1, cls.getId(), pool.get(i)));
        return toResponse(hero);
    }

    @Transactional(readOnly = true)
    public HeroResponse getHero(Long id) {
        return toResponse(heroes.findById(id).orElseThrow(() -> heroNotFound(id)));
    }

    /** The floor the hero is on and its enemy type only (stats stay hidden). */
    @Transactional(readOnly = true)
    public FloorResponse getFloor(Long id) {
        Hero hero = heroes.findById(id).orElseThrow(() -> heroNotFound(id));
        DungeonFloor floor = floors.findById(hero.getCurrentFloor())
                .orElseThrow(() -> new NotFoundException("FLOOR_NOT_FOUND", "Floor " + hero.getCurrentFloor() + " does not exist"));
        return new FloorResponse(floor.getFloorNumber(), floor.getEnemyType());
    }

    /**
     * Spends one pending level-up: the hero learns `power` (from its class pool, not yet active)
     * and forgets whatever is in `forgetSlot`, because only 4 slots exist.
     */
    @Transactional
    public HeroResponse learnPower(Long id, LearnPowerRequest req) {
        Hero hero = heroes.findByIdForUpdate(id).orElseThrow(() -> heroNotFound(id));
        if (hero.getPendingPowerPicks() <= 0)
            throw new ConflictException("NO_POWER_TO_LEARN", "This hero has no new power to learn. Level up first.");

        List<HeroPower> slots = heroPowers.findByIdHeroIdOrderByIdSlot(id);
        if (slots.stream().anyMatch(s -> s.getPower().getName().equalsIgnoreCase(req.power().trim())))
            throw new BadRequestException("POWER_ALREADY_ACTIVE", "'" + req.power() + "' is already one of the active powers");
        Power wanted = classPowers.findPoolByClassId(hero.getClassDef().getId()).stream()
                .filter(p -> p.getName().equalsIgnoreCase(req.power().trim())).findFirst()
                .orElseThrow(() -> new BadRequestException("POWER_NOT_IN_CLASS",
                        "'" + req.power() + "' is not a " + hero.getHeroClass() + " power"));

        HeroPower slot = slots.stream().filter(s -> s.getSlot() == req.forgetSlot()).findFirst()
                .orElseThrow(() -> new BadRequestException("VALIDATION_ERROR", "forgetSlot must be 1 to 4"));
        slot.setPower(wanted);                       // forget the old power, learn the new one
        slot.setCooldownRemaining(0);
        hero.setPendingPowerPicks(hero.getPendingPowerPicks() - 1);
        return toResponse(hero);
    }

    // ---- helpers -----------------------------------------------------------------------

    private HeroResponse toResponse(Hero hero) {
        List<HeroPower> slots = heroPowers.findByIdHeroIdOrderByIdSlot(hero.getId());
        List<PowerView> active = slots.stream().map(HeroService::view).toList();
        List<String> learnable = List.of();
        if (hero.getPendingPowerPicks() > 0) {
            List<String> equipped = slots.stream().map(s -> s.getPower().getName()).toList();
            learnable = classPowers.findPoolByClassId(hero.getClassDef().getId()).stream()
                    .map(Power::getName).filter(n -> !equipped.contains(n)).toList();
        }
        return new HeroResponse(hero.getId(), hero.getName(), hero.getGender(), hero.getHeroClass(),
                hero.getLevel(), hero.getXp(), progression.xpToNext(hero.getLevel()),
                hero.getHp(), hero.getMaxHp(), hero.getCoins(), hero.getCurrentFloor(),
                hero.getPendingPowerPicks(), active, learnable);
    }

    static PowerView view(HeroPower s) {
        Power p = s.getPower();
        return new PowerView(s.getSlot(), p.getName(), p.getType(), p.getValue(), p.getCooldown(), s.getCooldownRemaining());
    }

    private static NotFoundException heroNotFound(Long id) {
        return new NotFoundException("HERO_NOT_FOUND", "No hero with id " + id);
    }
}
