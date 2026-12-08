package com.aethra.controller;

import com.aethra.dto.InventoryResponse;
import com.aethra.dto.ItemRequest;
import com.aethra.dto.ItemView;
import com.aethra.dto.PotionUseResponse;
import com.aethra.service.StoreService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** HTTP endpoints of the store, the hero's inventory and potions. Only HTTP here; the rules are in StoreService. */
@RestController
@RequestMapping("/api")
public class StoreController {
    private final StoreService storeService;

    public StoreController(StoreService storeService) { this.storeService = storeService; }

    /** GET /api/store/items: every item with price and effect. */
    @GetMapping("/store/items")
    public List<ItemView> items() { return storeService.listItems(); }

    /** POST /api/heroes/{id}/store/buy  {"itemId":3}: 402 if the hero cannot pay. */
    @PostMapping("/heroes/{id}/store/buy")
    public InventoryResponse buy(@PathVariable Long id, @Valid @RequestBody ItemRequest request) {
        return storeService.buy(id, request.itemId());
    }

    /** POST /api/heroes/{id}/store/sell  {"itemId":3}: returns half the price. */
    @PostMapping("/heroes/{id}/store/sell")
    public InventoryResponse sell(@PathVariable Long id, @Valid @RequestBody ItemRequest request) {
        return storeService.sell(id, request.itemId());
    }

    /** GET /api/heroes/{id}/inventory: coins and items. */
    @GetMapping("/heroes/{id}/inventory")
    public InventoryResponse inventory(@PathVariable Long id) { return storeService.getInventory(id); }

    /** POST /api/heroes/{id}/potions/{itemId}/use: restore hp up to max_hp. */
    @PostMapping("/heroes/{id}/potions/{itemId}/use")
    public PotionUseResponse usePotion(@PathVariable Long id, @PathVariable Integer itemId) {
        return storeService.usePotion(id, itemId);
    }
}
