package com.aethra.service;

import com.aethra.dto.InventoryEntryView;
import com.aethra.entity.InventoryItem;
import com.aethra.entity.Item;
import com.aethra.error.NotFoundException;
import com.aethra.repository.InventoryItemRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The only place that changes inventory rows. The store, loot drops and quest rewards all go
 * through here. Callers hold the hero row lock, so adding to a stack cannot race.
 * Methods join the caller's transaction.
 */
@Service
public class InventoryService {
    private final InventoryItemRepository inventory;

    public InventoryService(InventoryItemRepository inventory) { this.inventory = inventory; }

    /** Adds `quantity` of `item`: increases the existing stack or creates a new one. */
    @Transactional
    public void add(Long heroId, Item item, int quantity) {
        inventory.findByIdHeroIdAndIdItemId(heroId, item.getId()).ifPresentOrElse(
                stack -> stack.setQuantity(stack.getQuantity() + quantity),
                () -> inventory.save(new InventoryItem(heroId, item, quantity)));
    }

    /** Fails with 404 unless the hero owns at least one of the item. */
    @Transactional(readOnly = true)
    public InventoryItem requireOwned(Long heroId, Integer itemId) {
        return inventory.findByIdHeroIdAndIdItemId(heroId, itemId)
                .filter(s -> s.getQuantity() > 0)
                .orElseThrow(() -> new NotFoundException("ITEM_NOT_IN_INVENTORY", "The hero does not own item " + itemId));
    }

    /** Removes one of the item (the stack disappears when it reaches 0); 404 if the hero does not own it. */
    @Transactional
    public void removeOne(Long heroId, Integer itemId) {
        InventoryItem stack = requireOwned(heroId, itemId);
        if (stack.getQuantity() <= 1) inventory.delete(stack);
        else stack.setQuantity(stack.getQuantity() - 1);
    }

    @Transactional(readOnly = true)
    public List<InventoryEntryView> view(Long heroId) {
        return inventory.findByIdHeroIdOrderByIdItemId(heroId).stream().map(InventoryService::toView).toList();
    }

    static InventoryEntryView toView(InventoryItem s) {
        Item i = s.getItem();
        String name = s.getCustomName() != null ? s.getCustomName() : i.getName();
        return new InventoryEntryView(i.getId(), name, i.getItemType(), s.getQuantity(), s.isEquipped(),
                i.getEffectType(), i.getEffectValue(), i.getSellValue(), i.isCreative());
    }
}
