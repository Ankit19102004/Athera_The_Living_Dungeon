package com.aethra.service;

import com.aethra.entity.DungeonFloor;
import com.aethra.entity.Hero;
import com.aethra.entity.Item;
import com.aethra.repository.ItemRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Loot drops after a won fight: loads the items that can drop on the floor, rolls with the
 * battle's seed (see LootRoller) and puts the dropped item into the hero's inventory.
 * Joins the battle's transaction.
 */
@Service
public class LootService {
    private final ItemRepository items;
    private final InventoryService inventory;

    public LootService(ItemRepository items, InventoryService inventory) {
        this.items = items;
        this.inventory = inventory;
    }

    @Transactional
    public Optional<Item> rollAndGrant(Hero hero, DungeonFloor floor, long seed) {
        List<Item> candidates = items.findDroppable(floor.getFloorNumber());
        Optional<Item> drop = LootRoller.roll(floor.getFloorNumber(), seed, candidates);
        drop.ifPresent(item -> inventory.add(hero.getId(), item, 1));
        return drop;
    }
}
