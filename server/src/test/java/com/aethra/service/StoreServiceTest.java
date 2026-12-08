package com.aethra.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aethra.dto.InventoryResponse;
import com.aethra.dto.PotionUseResponse;
import com.aethra.entity.ClassDef;
import com.aethra.entity.Hero;
import com.aethra.entity.Item;
import com.aethra.error.ConflictException;
import com.aethra.error.NotFoundException;
import com.aethra.error.PaymentRequiredException;
import com.aethra.repository.BattleStateRepository;
import com.aethra.repository.HeroRepository;
import com.aethra.repository.ItemRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/** Unit tests of the store rules: buying, selling and drinking potions. Repositories are mocks. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StoreServiceTest {
    @Mock HeroRepository heroes;
    @Mock ItemRepository items;
    @Mock InventoryService inventory;
    @Mock BattleStateRepository battles;

    StoreService service;
    Hero hero;
    Item sword, potion, shield;

    private static Item item(int id, String name, String type, int price, String effect, int value) {
        Item i = new Item(name, type, price, effect, value, new BigDecimal("0.0500"), 1, false);
        i.setId(id);
        return i;
    }

    @BeforeEach
    void setUp() {
        service = new StoreService(heroes, items, inventory, battles);
        hero = new Hero("Aria", "female", new ClassDef((short) 1, "Warrior", 60, 10));
        hero.setId(7L);
        sword = item(1, "Iron Sword", "weapon", 150, "attack_bonus", 4);
        potion = item(4, "Health Potion", "potion", 25, "heal_hp", 30);
        shield = item(2, "Wooden Shield", "shield", 25, "defense_bonus", 1);   // odd price on purpose below
        when(heroes.findByIdForUpdate(7L)).thenReturn(Optional.of(hero));
        when(items.findById(1)).thenReturn(Optional.of(sword));
        when(items.findById(4)).thenReturn(Optional.of(potion));
        when(items.findById(2)).thenReturn(Optional.of(shield));
        when(inventory.view(7L)).thenReturn(List.of());
    }

    @Test
    void buyingWithNotEnoughCoinsIs402AndChangesNothing() {
        hero.setCoins(149);                                           // the sword costs 150

        assertThatThrownBy(() -> service.buy(7L, 1))
                .isInstanceOfSatisfying(PaymentRequiredException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(402);
                    assertThat(e.getCode()).isEqualTo("INSUFFICIENT_COINS");
                });
        assertThat(hero.getCoins()).isEqualTo(149);
        verify(inventory, never()).add(anyLong(), any(), anyInt());
    }

    @Test
    void buyingSubtractsThePriceAndAddsTheItem() {
        hero.setCoins(200);

        InventoryResponse r = service.buy(7L, 1);

        assertThat(hero.getCoins()).isEqualTo(50);
        assertThat(r.coins()).isEqualTo(50);
        verify(inventory).add(7L, sword, 1);
    }

    @Test
    void havingExactlyThePriceIsEnough() {
        hero.setCoins(150);
        service.buy(7L, 1);
        assertThat(hero.getCoins()).isZero();
    }

    @Test
    void sellingReturnsHalfThePriceAndRemovesTheItem() {
        hero.setCoins(10);

        InventoryResponse r = service.sell(7L, 1);                    // 150 / 2 = 75

        assertThat(hero.getCoins()).isEqualTo(85);
        assertThat(r.coins()).isEqualTo(85);
        verify(inventory).removeOne(7L, 1);
    }

    @Test
    void sellingAnOddPriceRoundsHalfDown() {
        hero.setCoins(0);
        service.sell(7L, 2);                                          // 25 / 2 = 12
        assertThat(hero.getCoins()).isEqualTo(12);
    }

    @Test
    void sellingAnItemTheHeroDoesNotOwnIs404AndPaysNothing() {
        hero.setCoins(10);
        doThrow(new NotFoundException("ITEM_NOT_IN_INVENTORY", "not owned")).when(inventory).removeOne(7L, 1);

        assertThatThrownBy(() -> service.sell(7L, 1))
                .isInstanceOfSatisfying(NotFoundException.class, e -> assertThat(e.getStatus().value()).isEqualTo(404));
        assertThat(hero.getCoins()).isEqualTo(10);
    }

    @Test
    void unknownItemsAndHeroesAre404() {
        assertThatThrownBy(() -> service.buy(7L, 99))
                .isInstanceOfSatisfying(NotFoundException.class, e -> assertThat(e.getCode()).isEqualTo("ITEM_NOT_FOUND"));
        when(heroes.findByIdForUpdate(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.buy(99L, 1))
                .isInstanceOfSatisfying(NotFoundException.class, e -> assertThat(e.getCode()).isEqualTo("HERO_NOT_FOUND"));
    }

    @Test
    void coinsNeverGoBelowZero() {
        hero.setCoins(-50);
        assertThat(hero.getCoins()).isZero();
    }

    @Test
    void aPotionRestoresHpUpToMaxHpAndIsUsedUp() {
        hero.setHp(50);                                               // 10 missing, potion heals 30

        PotionUseResponse r = service.usePotion(7L, 4);

        assertThat(r.healed()).isEqualTo(10);
        assertThat(hero.getHp()).isEqualTo(60);
        assertThat(r.hp()).isEqualTo(60);
        verify(inventory).requireOwned(7L, 4);
        verify(inventory).removeOne(7L, 4);
    }

    @Test
    void aPotionHealsItsFullAmountWhenThereIsRoom() {
        hero.setHp(10);
        assertThat(service.usePotion(7L, 4).healed()).isEqualTo(30);
        assertThat(hero.getHp()).isEqualTo(40);
    }

    @Test
    void aDefeatedHeroWithZeroHpCanDrinkAPotion() {
        hero.setHp(0);
        service.usePotion(7L, 4);
        assertThat(hero.getHp()).isEqualTo(30);
    }

    @Test
    void usingANonPotionIs409() {
        hero.setHp(10);
        assertThatThrownBy(() -> service.usePotion(7L, 1))
                .isInstanceOfSatisfying(ConflictException.class, e -> assertThat(e.getCode()).isEqualTo("NOT_A_POTION"));
        verify(inventory, never()).removeOne(anyLong(), anyInt());
    }

    @Test
    void aPotionAtFullHpIs409AndIsNotConsumed() {
        assertThat(hero.getHp()).isEqualTo(hero.getMaxHp());
        assertThatThrownBy(() -> service.usePotion(7L, 4))
                .isInstanceOfSatisfying(ConflictException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(409);
                    assertThat(e.getCode()).isEqualTo("HERO_AT_FULL_HP");
                });
        verify(inventory, never()).removeOne(anyLong(), anyInt());
    }

    @Test
    void potionsCannotBeUsedDuringABattle() {
        hero.setHp(10);
        when(battles.existsById(7L)).thenReturn(true);
        assertThatThrownBy(() -> service.usePotion(7L, 4))
                .isInstanceOfSatisfying(ConflictException.class, e -> assertThat(e.getCode()).isEqualTo("BATTLE_IN_PROGRESS"));
        assertThat(hero.getHp()).isEqualTo(10);
    }
}
