package com.aethra.service;

import com.aethra.dto.HeroQuestsResponse;
import com.aethra.dto.QuestCatalogResponse;
import com.aethra.dto.QuestUpdateView;
import com.aethra.dto.QuestView;
import com.aethra.entity.Hero;
import com.aethra.entity.HeroQuest;
import com.aethra.entity.Quest;
import com.aethra.entity.RewardTableEntry;
import com.aethra.error.ConflictException;
import com.aethra.error.NotFoundException;
import com.aethra.repository.HeroQuestRepository;
import com.aethra.repository.HeroRepository;
import com.aethra.repository.QuestRepository;
import com.aethra.repository.RewardTableRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Quest rules: listing quests (with today's daily quest), accepting them (max 3 active),
 * and counting kills. recordKill() is called by BattleService inside the battle's transaction,
 * so progress and rewards are saved together with the fight result.
 */
@Service
public class QuestService {
    public static final int MAX_ACTIVE_QUESTS = 3;
    private static final long GOLDEN = 0x9E3779B97F4A7C15L;     // mixes the quest id into the reward seed

    private final HeroRepository heroes;
    private final QuestRepository quests;
    private final HeroQuestRepository heroQuests;
    private final RewardTableRepository rewardTable;
    private final InventoryService inventory;
    private final QuestGenerator generator;
    private final Clock clock;

    public QuestService(HeroRepository heroes, QuestRepository quests, HeroQuestRepository heroQuests,
                        RewardTableRepository rewardTable, InventoryService inventory,
                        QuestGenerator generator, Clock clock) {
        this.heroes = heroes; this.quests = quests; this.heroQuests = heroQuests;
        this.rewardTable = rewardTable; this.inventory = inventory; this.generator = generator; this.clock = clock;
    }

    /** All quests with the hero's status on each, and today's daily quest. */
    @Transactional(readOnly = true)
    public QuestCatalogResponse catalog(Long heroId) {
        heroes.findById(heroId).orElseThrow(() -> heroNotFound(heroId));
        LocalDate today = LocalDate.now(clock);
        Integer dailyId = dailyQuestId(today);
        Map<Integer, HeroQuest> mine = heroQuests.findByIdHeroId(heroId).stream()
                .collect(Collectors.toMap(h -> h.getQuest().getId(), Function.identity()));
        List<QuestView> all = quests.findAllByOrderByIdAsc().stream()
                .map(q -> view(q, q.getId().equals(dailyId), mine.get(q.getId()))).toList();
        QuestView daily = all.stream().filter(QuestView::daily).findFirst().orElse(null);
        return new QuestCatalogResponse(today, daily, all);
    }

    /** Accepts a quest: 409 if it is already active/done or the hero already has 3 active quests. */
    @Transactional
    public QuestView accept(Long heroId, Integer questId) {
        heroes.findByIdForUpdate(heroId).orElseThrow(() -> heroNotFound(heroId));   // lock: the "max 3" check cannot race
        Quest quest = quests.findById(questId)
                .orElseThrow(() -> new NotFoundException("QUEST_NOT_FOUND", "No quest with id " + questId));

        heroQuests.findByIdHeroIdAndIdQuestId(heroId, questId).ifPresent(existing -> {
            throw new ConflictException(existing.isActive() ? "QUEST_ALREADY_ACTIVE" : "QUEST_ALREADY_DONE",
                    "Quest '" + quest.getTitle() + "' is already " + existing.getStatus() + ".");
        });
        if (heroQuests.countByIdHeroIdAndStatus(heroId, HeroQuest.ACTIVE) >= MAX_ACTIVE_QUESTS)
            throw new ConflictException("TOO_MANY_ACTIVE_QUESTS",
                    "A hero can have at most " + MAX_ACTIVE_QUESTS + " active quests.");

        HeroQuest accepted = heroQuests.save(new HeroQuest(heroId, quest));
        return view(quest, quest.getId().equals(dailyQuestId(LocalDate.now(clock))), accepted);
    }

    /** The hero's active and completed quests with progress. */
    @Transactional(readOnly = true)
    public HeroQuestsResponse heroQuests(Long heroId) {
        heroes.findById(heroId).orElseThrow(() -> heroNotFound(heroId));
        Integer dailyId = dailyQuestId(LocalDate.now(clock));
        List<HeroQuest> mine = heroQuests.findByIdHeroId(heroId).stream()
                .sorted(Comparator.comparing(h -> h.getQuest().getId())).toList();
        return new HeroQuestsResponse(
                mine.stream().filter(HeroQuest::isActive)
                        .map(h -> view(h.getQuest(), h.getQuest().getId().equals(dailyId), h)).toList(),
                mine.stream().filter(h -> !h.isActive())
                        .map(h -> view(h.getQuest(), h.getQuest().getId().equals(dailyId), h)).toList());
    }

    /**
     * A hero defeated an enemy of `enemyType`: every matching active quest gains 1 progress.
     * A quest that reaches its target becomes done and pays its reward. It is no longer "active"
     * afterwards, so the reward can only be paid once. `seed` (the battle seed) makes random
     * rewards repeatable. Called inside the battle's transaction.
     */
    @Transactional
    public List<QuestUpdateView> recordKill(Hero hero, String enemyType, long seed) {
        List<QuestUpdateView> updates = new ArrayList<>();
        for (HeroQuest hq : heroQuests.findByIdHeroIdAndStatus(hero.getId(), HeroQuest.ACTIVE)) {
            Quest quest = hq.getQuest();
            if (!quest.matches(enemyType)) continue;

            hq.setProgress(Math.min(quest.getTargetCount(), hq.getProgress() + 1));
            boolean done = hq.getProgress() >= quest.getTargetCount();
            String reward = null;
            if (done) {
                hq.setStatus(HeroQuest.DONE);
                hq.setCompletedAt(clock.instant());
                reward = payReward(hero, quest, seed);
            }
            updates.add(new QuestUpdateView(quest.getId(), quest.getTitle(), hq.getProgress(),
                    quest.getTargetCount(), done, reward));
        }
        return updates;
    }

    /** Stub for later: stores (once) the fixed quest the placeholder generator returns. */
    @Transactional
    public Quest createGeneratedQuest(Hero hero) {
        QuestTemplate t = generator.generate(hero);
        return quests.findByTitle(t.title()).orElseGet(() -> {
            Quest q = new Quest(null, t.title(), t.giver(), Quest.GENERATED, t.targetEnemyType(),
                    t.targetCount(), t.coinReward(), null);
            q.setDescription(t.description());
            return quests.save(q);
        });
    }

    // ---- helpers -----------------------------------------------------------------------

    /** Pays a finished quest's reward (fixed, or drawn from the reward table) and describes it. */
    private String payReward(Hero hero, Quest quest, long seed) {
        List<String> parts = new ArrayList<>();
        if (quest.isRandomReward()) {
            List<RewardTableEntry> table = rewardTable.findAllByOrderByIdAsc();
            RewardTableEntry entry = RewardRoller.pick(table, seed ^ (quest.getId() * GOLDEN)).orElse(null);
            if (entry != null && "coins".equals(entry.getRewardType())) {
                hero.setCoins(hero.getCoins() + entry.getCoins());
                parts.add(entry.getCoins() + " coins");
            } else if (entry != null && entry.getItem() != null) {
                inventory.add(hero.getId(), entry.getItem(), 1);
                parts.add(entry.getItem().getName());
            }
        } else {
            if (quest.getCoinReward() > 0) {
                hero.setCoins(hero.getCoins() + quest.getCoinReward());
                parts.add(quest.getCoinReward() + " coins");
            }
            if (quest.getItemReward() != null) {
                inventory.add(hero.getId(), quest.getItemReward(), 1);
                parts.add(quest.getItemReward().getName());
            }
        }
        return parts.isEmpty() ? "no reward" : String.join(" + ", parts);
    }

    private Integer dailyQuestId(LocalDate date) {
        return DailyQuestSelector.select(date, quests.findByQuestTypeOrderByIdAsc(Quest.CREATOR))
                .map(Quest::getId).orElse(null);
    }

    private static QuestView view(Quest q, boolean daily, HeroQuest hq) {
        return new QuestView(q.getId(), q.getTitle(), q.getGiver(), q.getDescription(), q.getQuestType(),
                q.getTargetEnemyType(), q.getTargetCount(), q.getCoinReward(),
                q.getItemReward() == null ? null : q.getItemReward().getName(),
                q.isRandomReward(), daily,
                hq == null ? "available" : hq.getStatus(), hq == null ? 0 : hq.getProgress());
    }

    private static NotFoundException heroNotFound(Long id) {
        return new NotFoundException("HERO_NOT_FOUND", "No hero with id " + id);
    }
}
