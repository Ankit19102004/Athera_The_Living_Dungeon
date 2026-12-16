package com.aethra.service;

import com.aethra.dto.InventoryResponse;
import com.aethra.dto.ItemView;
import com.aethra.dto.PotionUseResponse;
import com.aethra.entity.Hero;
import com.aethra.entity.Item;
import com.aethra.error.ConflictException;
import com.aethra.error.NotFoundException;
import com.aethra.error.PaymentRequiredException;
import com.aethra.repository.BattleStateRepository;
import com.aethra.repository.HeroRepository;
import com.aethra.repository.ItemRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The store and the inventory rules: buy (price in coins), sell (half the price back) and
 * drinking potions outside battle. Every change locks the hero row first and runs in one
 * transaction, so coins and inventory always change together or not at all.
 */
@Service
public class StoreService {
    private final HeroRepository heroes;
    private final ItemRepository items;
    private final InventoryService inventory;
    private final BattleStateRepository battles;

    public StoreService(HeroRepository heroes, ItemRepository items, InventoryService inventory,
                        BattleStateRepository battles) {
        this.heroes = heroes; this.items = items; this.inventory = inventory; this.battles = battles;
    }

    @Transactional(readOnly = true)
    public List<ItemView> listItems() {
        // items priced 0 (the Ember Lantern) are drop-only: they are not for sale
        return items.findAllByOrderByIdAsc().stream().filter(i -> i.getPrice() > 0).map(ItemView::of).toList();
    }

    /** Buys one item: 402 if the hero cannot afford it. Subtracts the price and adds the item. */
    @Transactional
    public InventoryResponse buy(Long heroId, Integer itemId) {
        Hero hero = lockHero(heroId);
        Item item = findItem(itemId);
        if (item.getPrice() <= 0)
            throw new ConflictException("NOT_FOR_SALE", "'" + item.getName() + "' cannot be bought; it can only be found.");
        if (hero.getCoins() < item.getPrice())
            throw new PaymentRequiredException("INSUFFICIENT_COINS", "'" + item.getName() + "' costs "
                    + item.getPrice() + " coins but the hero has only " + hero.getCoins() + ".");
        hero.setCoins(hero.getCoins() - item.getPrice());
        inventory.add(heroId, item, 1);
        return snapshot(hero);
    }

    /** Sells one item for half its price: 404 if the hero does not own it. */
    @Transactional
    public InventoryResponse sell(Long heroId, Integer itemId) {
        Hero hero = lockHero(heroId);
        Item item = findItem(itemId);
        inventory.removeOne(heroId, itemId);                 // 404 if not owned
        hero.setCoins(hero.getCoins() + item.getSellValue());
        return snapshot(hero);
    }

    /**
     * Drinks a potion outside battle: restores hp up to max_hp and removes one potion.
     * 409 if the item is not a potion, a fight is in progress or the hero is at full hp.
     * (A defeated hero with 0 hp can drink one to get back on their feet.)
     */
    @Transactional
    public PotionUseResponse usePotion(Long heroId, Integer itemId) {
        Hero hero = lockHero(heroId);
        Item item = findItem(itemId);
        if (!item.isPotion())
            throw new ConflictException("NOT_A_POTION", "'" + item.getName() + "' is not a potion.");
        if (battles.existsById(heroId))
            throw new ConflictException("BATTLE_IN_PROGRESS", "Potions can only be used outside battle.");
        inventory.requireOwned(heroId, itemId);              // 404 if not owned
        if (hero.getHp() >= hero.getMaxHp())
            throw new ConflictException("HERO_AT_FULL_HP", "The hero is already at full hp.");

        int missing = hero.getMaxHp() - hero.getHp();
        int healed = "full_heal".equals(item.getEffectType()) ? missing : Math.min(missing, item.getEffectValue());
        hero.setHp(hero.getHp() + healed);
        inventory.removeOne(heroId, itemId);
        return new PotionUseResponse(healed, hero.getHp(), hero.getMaxHp(), hero.getCoins(), inventory.view(heroId));
    }

    @Transactional(readOnly = true)
    public InventoryResponse getInventory(Long heroId) {
        Hero hero = heroes.findById(heroId).orElseThrow(() -> heroNotFound(heroId));
        return snapshot(hero);
    }

    // ---- helpers -----------------------------------------------------------------------

    private Hero lockHero(Long heroId) {
        return heroes.findByIdForUpdate(heroId).orElseThrow(() -> heroNotFound(heroId));
    }

    private Item findItem(Integer itemId) {
        return items.findById(itemId)
                .orElseThrow(() -> new NotFoundException("ITEM_NOT_FOUND", "No item with id " + itemId));
    }

    private InventoryResponse snapshot(Hero hero) {
        return new InventoryResponse(hero.getCoins(), inventory.view(hero.getId()));
    }

    private static NotFoundException heroNotFound(Long id) {
        return new NotFoundException("HERO_NOT_FOUND", "No hero with id " + id);
    }
}
