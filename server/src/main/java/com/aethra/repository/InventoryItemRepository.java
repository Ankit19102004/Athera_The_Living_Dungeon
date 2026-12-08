package com.aethra.repository;

import com.aethra.entity.InventoryItem;
import com.aethra.entity.InventoryItemId;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Database access for hero inventories. */
public interface InventoryItemRepository extends JpaRepository<InventoryItem, InventoryItemId> {
    List<InventoryItem> findByIdHeroIdOrderByIdItemId(Long heroId);
    Optional<InventoryItem> findByIdHeroIdAndIdItemId(Long heroId, Integer itemId);
}
