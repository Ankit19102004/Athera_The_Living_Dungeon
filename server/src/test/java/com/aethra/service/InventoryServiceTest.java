package com.aethra.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aethra.entity.InventoryItem;
import com.aethra.entity.Item;
import com.aethra.error.NotFoundException;
import com.aethra.repository.InventoryItemRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/** Tests of the inventory stacks: add, remove one, ownership check. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class InventoryServiceTest {
    @Mock InventoryItemRepository repo;
    InventoryService service;
    Item potion;

    @BeforeEach
    void setUp() {
        service = new InventoryService(repo);
        potion = new Item("Health Potion", "potion", 25, "heal_hp", 30, new BigDecimal("0.2000"), 1, false);
        potion.setId(4);
        when(repo.findByIdHeroIdAndIdItemId(7L, 4)).thenReturn(Optional.empty());
    }

    @Test
    void addingANewItemCreatesAStack() {
        service.add(7L, potion, 1);
        ArgumentCaptor<InventoryItem> saved = ArgumentCaptor.forClass(InventoryItem.class);
        verify(repo).save(saved.capture());
        assertThat(saved.getValue().getQuantity()).isEqualTo(1);
        assertThat(saved.getValue().getItem()).isSameAs(potion);
    }

    @Test
    void addingAnOwnedItemIncreasesTheStack() {
        InventoryItem stack = new InventoryItem(7L, potion, 2);
        when(repo.findByIdHeroIdAndIdItemId(7L, 4)).thenReturn(Optional.of(stack));
        service.add(7L, potion, 1);
        assertThat(stack.getQuantity()).isEqualTo(3);
        verify(repo, never()).save(any());
    }

    @Test
    void removingOneKeepsTheRestAndDeletesTheEmptyStack() {
        InventoryItem stack = new InventoryItem(7L, potion, 2);
        when(repo.findByIdHeroIdAndIdItemId(7L, 4)).thenReturn(Optional.of(stack));

        service.removeOne(7L, 4);
        assertThat(stack.getQuantity()).isEqualTo(1);
        verify(repo, never()).delete(any());

        service.removeOne(7L, 4);
        verify(repo).delete(stack);
    }

    @Test
    void removingAnItemTheHeroDoesNotOwnIs404() {
        assertThatThrownBy(() -> service.removeOne(7L, 4))
                .isInstanceOfSatisfying(NotFoundException.class,
                        e -> assertThat(e.getCode()).isEqualTo("ITEM_NOT_IN_INVENTORY"));
    }
}
