package com.aethra.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aethra.dto.QuestCatalogResponse;
import com.aethra.dto.QuestUpdateView;
import com.aethra.dto.QuestView;
import com.aethra.entity.ClassDef;
import com.aethra.entity.Hero;
import com.aethra.entity.HeroQuest;
import com.aethra.entity.Item;
import com.aethra.entity.Quest;
import com.aethra.entity.RewardTableEntry;
import com.aethra.error.ConflictException;
import com.aethra.error.NotFoundException;
import com.aethra.repository.HeroQuestRepository;
import com.aethra.repository.HeroRepository;
import com.aethra.repository.QuestRepository;
import com.aethra.repository.RewardTableRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/** Unit tests of the quest rules (accepting, the limit of 3, progress, rewards, daily quest, generator stub). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class QuestServiceTest {
    @Mock HeroRepository heroes;
    @Mock QuestRepository quests;
    @Mock HeroQuestRepository heroQuests;
    @Mock RewardTableRepository rewardTable;
    @Mock InventoryService inventory;

    final Clock clock = Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneOffset.UTC);
    QuestService service;
    Hero hero;
    Item potion;
    Quest slimeQuest;
    final List<HeroQuest> stored = new ArrayList<>();           // what the "database" holds for hero 7

    @BeforeEach
    void setUp() {
        service = new QuestService(heroes, quests, heroQuests, rewardTable, inventory, new StubQuestGenerator(), clock);
        hero = new Hero("Aria", "female", new ClassDef((short) 1, "Warrior", 60, 10));
        hero.setId(7L);
        potion = new Item("Health Potion", "potion", 25, "heal_hp", 30, new BigDecimal("0.2000"), 1, false);
        potion.setId(4);
        slimeQuest = new Quest(1, "Slime cleanup", "Old Marta", Quest.CREATOR, "slime", 3, 30, potion);

        when(heroes.findByIdForUpdate(7L)).thenReturn(Optional.of(hero));
        when(heroes.findById(7L)).thenReturn(Optional.of(hero));
        when(quests.findById(1)).thenReturn(Optional.of(slimeQuest));
        // a tiny fake of the hero_quests table: statuses are respected, like the real query
        when(heroQuests.findByIdHeroIdAndStatus(eq(7L), any())).thenAnswer(inv ->
                stored.stream().filter(h -> h.getStatus().equals(inv.getArgument(1))).toList());
        when(heroQuests.countByIdHeroIdAndStatus(eq(7L), any())).thenAnswer(inv ->
                stored.stream().filter(h -> h.getStatus().equals(inv.getArgument(1))).count());
        when(heroQuests.findByIdHeroId(7L)).thenAnswer(inv -> List.copyOf(stored));
        when(heroQuests.findByIdHeroIdAndIdQuestId(eq(7L), anyInt())).thenAnswer(inv ->
                stored.stream().filter(h -> h.getQuest().getId().equals(inv.getArgument(1))).findFirst());
        when(heroQuests.save(any(HeroQuest.class))).thenAnswer(inv -> { stored.add(inv.getArgument(0)); return inv.getArgument(0); });
    }

    private HeroQuest activeQuest(int id, String enemy, int target) {
        HeroQuest hq = new HeroQuest(7L, new Quest(id, "Quest " + id, "NPC", Quest.CREATOR, enemy, target, 10, null));
        stored.add(hq);
        return hq;
    }

    // ---- accepting -------------------------------------------------------------------

    @Test
    void acceptingAQuestMakesItActiveWithZeroProgress() {
        QuestView v = service.accept(7L, 1);

        assertThat(v.status()).isEqualTo("active");
        assertThat(v.progress()).isZero();
        assertThat(stored).hasSize(1);
    }

    @Test
    void acceptingAFourthActiveQuestIs409() {
        activeQuest(11, "slime", 5);
        activeQuest(12, "skeleton", 5);
        activeQuest(13, "demon", 3);                       // three active quests already

        assertThatThrownBy(() -> service.accept(7L, 1))
                .isInstanceOfSatisfying(ConflictException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(409);
                    assertThat(e.getCode()).isEqualTo("TOO_MANY_ACTIVE_QUESTS");
                });
        verify(heroQuests, never()).save(any());
    }

    @Test
    void aFinishedQuestDoesNotCountTowardsTheLimitOfThree() {
        activeQuest(11, "slime", 5);
        activeQuest(12, "skeleton", 5);
        HeroQuest done = activeQuest(13, "demon", 3);
        done.setStatus(HeroQuest.DONE);

        assertThat(service.accept(7L, 1).status()).isEqualTo("active");
    }

    @Test
    void acceptingAQuestThatIsAlreadyActiveOrDoneIs409() {
        HeroQuest existing = new HeroQuest(7L, slimeQuest);
        stored.add(existing);
        assertThatThrownBy(() -> service.accept(7L, 1))
                .isInstanceOfSatisfying(ConflictException.class, e -> assertThat(e.getCode()).isEqualTo("QUEST_ALREADY_ACTIVE"));

        existing.setStatus(HeroQuest.DONE);
        assertThatThrownBy(() -> service.accept(7L, 1))
                .isInstanceOfSatisfying(ConflictException.class, e -> assertThat(e.getCode()).isEqualTo("QUEST_ALREADY_DONE"));
    }

    @Test
    void anUnknownQuestOrHeroIs404() {
        assertThatThrownBy(() -> service.accept(7L, 99))
                .isInstanceOfSatisfying(NotFoundException.class, e -> assertThat(e.getCode()).isEqualTo("QUEST_NOT_FOUND"));
        when(heroes.findByIdForUpdate(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.accept(99L, 1))
                .isInstanceOfSatisfying(NotFoundException.class, e -> assertThat(e.getCode()).isEqualTo("HERO_NOT_FOUND"));
    }

    // ---- progress and rewards --------------------------------------------------------

    @Test
    void reachingTheTargetCompletesTheQuestAndPaysTheRewardOnlyOnce() {
        HeroQuest hq = new HeroQuest(7L, slimeQuest);       // slime x3: 30 coins + a Health Potion
        stored.add(hq);

        List<QuestUpdateView> first = service.recordKill(hero, "slime", 100L);
        assertThat(first.get(0).progress()).isEqualTo(1);
        assertThat(first.get(0).completed()).isFalse();
        assertThat(hero.getCoins()).isZero();               // no reward before the target

        service.recordKill(hero, "slime", 101L);
        List<QuestUpdateView> third = service.recordKill(hero, "slime", 102L);

        assertThat(third.get(0).completed()).isTrue();
        assertThat(third.get(0).reward()).isEqualTo("30 coins + Health Potion");
        assertThat(hq.getStatus()).isEqualTo("done");
        assertThat(hq.getCompletedAt()).isEqualTo(clock.instant());
        assertThat(hero.getCoins()).isEqualTo(30);
        verify(inventory, times(1)).add(7L, potion, 1);

        // more slimes afterwards change nothing: the quest is done and is not paid again
        assertThat(service.recordKill(hero, "slime", 103L)).isEmpty();
        assertThat(service.recordKill(hero, "slime", 104L)).isEmpty();
        assertThat(hero.getCoins()).isEqualTo(30);
        verify(inventory, times(1)).add(7L, potion, 1);
        assertThat(hq.getProgress()).isEqualTo(3);
    }

    @Test
    void onlyMatchingEnemiesCountAndAnyEnemyQuestsCountEveryEnemy() {
        HeroQuest slimes = activeQuest(11, "slime", 5);
        HeroQuest bones = activeQuest(12, "skeleton", 5);
        HeroQuest anyone = activeQuest(13, null, 5);

        List<QuestUpdateView> updates = service.recordKill(hero, "skeleton", 1L);

        assertThat(slimes.getProgress()).isZero();
        assertThat(bones.getProgress()).isEqualTo(1);
        assertThat(anyone.getProgress()).isEqualTo(1);
        assertThat(updates).extracting(QuestUpdateView::questId).containsExactlyInAnyOrder(12, 13);
    }

    @Test
    void aQuestThatWasNeverAcceptedGetsNoProgress() {
        assertThat(service.recordKill(hero, "slime", 1L)).isEmpty();
    }

    @Test
    void aRandomRewardQuestPaysFromTheRewardTableAndTheSameSeedGivesTheSameReward() {
        Quest mystery = new Quest(9, "Mystery bounty", "Stranger", Quest.RANDOM_REWARD, null, 1, 0, null);
        List<RewardTableEntry> table = List.of(
                new RewardTableEntry("coins", 25, null, 4), new RewardTableEntry("coins", 100, null, 2),
                new RewardTableEntry("item", null, potion, 3));
        when(rewardTable.findAllByOrderByIdAsc()).thenReturn(table);

        String[] rewards = new String[2];
        for (int run = 0; run < 2; run++) {                 // same hero state, same seed, twice
            stored.clear();
            hero.setCoins(0);
            stored.add(new HeroQuest(7L, mystery));
            rewards[run] = service.recordKill(hero, "slime", 4242L).get(0).reward();
        }

        assertThat(rewards[0]).isNotNull().isEqualTo(rewards[1]);
        assertThat(rewards[0]).isIn("25 coins", "100 coins", "Health Potion");
    }

    // ---- daily quest and generator stub ----------------------------------------------

    @Test
    void theCatalogShowsTheSameDailyQuestForEveryHeroOnTheSameDate() {
        List<Quest> creators = List.of(slimeQuest,
                new Quest(2, "Bone collector", "Captain Roe", Quest.CREATOR, "skeleton", 5, 40, null),
                new Quest(3, "Demon hunt", "Sister Elen", Quest.CREATOR, "demon", 3, 150, null));
        when(quests.findByQuestTypeOrderByIdAsc(Quest.CREATOR)).thenReturn(creators);
        when(quests.findAllByOrderByIdAsc()).thenReturn(creators);
        Hero other = new Hero("Brom", "male", new ClassDef((short) 1, "Warrior", 60, 10));
        other.setId(8L);
        when(heroes.findById(8L)).thenReturn(Optional.of(other));
        when(heroQuests.findByIdHeroId(8L)).thenReturn(List.of());

        QuestCatalogResponse forAria = service.catalog(7L);
        QuestCatalogResponse forBrom = service.catalog(8L);

        assertThat(forAria.date()).isEqualTo(LocalDate.of(2026, 12, 8));
        assertThat(forAria.dailyQuest().id()).isEqualTo(forBrom.dailyQuest().id());
        assertThat(forAria.dailyQuest().id())
                .isEqualTo(DailyQuestSelector.select(LocalDate.of(2026, 12, 8), creators).orElseThrow().getId());
        assertThat(forAria.quests().stream().filter(QuestView::daily)).hasSize(1);
        assertThat(forAria.quests()).allMatch(q -> q.status().equals("available"));
    }

    @Test
    void theGeneratorStubReturnsTheSameFixedQuestAndItIsStoredOnce() {
        when(quests.findByTitle(any())).thenReturn(Optional.empty());
        when(quests.save(any(Quest.class))).thenAnswer(inv -> inv.getArgument(0));

        Quest a = service.createGeneratedQuest(hero);
        Quest b = service.createGeneratedQuest(hero);

        assertThat(a.getQuestType()).isEqualTo(Quest.GENERATED);
        assertThat(a.getTitle()).isEqualTo("Whispers of the Dungeon").isEqualTo(b.getTitle());
        assertThat(a.getTargetCount()).isEqualTo(5);
        assertThat(new StubQuestGenerator().generate(hero)).isEqualTo(new StubQuestGenerator().generate(other()));
    }

    private Hero other() {
        Hero h = new Hero("Someone else", "male", new ClassDef((short) 2, "Mage", 40, 10));
        h.setId(99L);
        return h;
    }
}
