package com.aethra.entity;

import jakarta.persistence.*;

/**
 * A quest definition (table `quests`).
 *  - questType: creator (written by hand), random_reward (reward drawn from quest_reward_table
 *    when completed) or generated (placeholder for later).
 *  - targetEnemyType: which enemy type counts toward it (null = any enemy).
 *  - targetCount: how many such enemies must be defeated.
 *  - coinReward / itemReward: the fixed reward (unused for random_reward quests).
 */
@Entity
@Table(name = "quests")
public class Quest {
    public static final String CREATOR = "creator";
    public static final String RANDOM_REWARD = "random_reward";
    public static final String GENERATED = "generated";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column(nullable = false, length = 120)
    private String title;
    @Column(nullable = false, length = 60)
    private String giver;
    @Column(nullable = false)
    private String description = "";
    @Column(name = "quest_type", nullable = false, length = 13)
    private String questType = CREATOR;
    @Column(name = "target_enemy_type", length = 10)
    private String targetEnemyType;
    @Column(name = "target_count", nullable = false)
    private int targetCount = 1;
    @Column(name = "coin_reward", nullable = false)
    private int coinReward;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "item_reward_id")
    private Item itemReward;            // optional

    protected Quest() {}
    public Quest(Integer id, String title, String giver, String questType, String targetEnemyType,
                 int targetCount, int coinReward, Item itemReward) {
        this.id = id; this.title = title; this.giver = giver; this.questType = questType;
        this.targetEnemyType = targetEnemyType; this.targetCount = targetCount;
        this.coinReward = coinReward; this.itemReward = itemReward;
    }

    public Integer getId() { return id; }
    public String getTitle() { return title; }
    public String getGiver() { return giver; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getQuestType() { return questType; }
    public String getTargetEnemyType() { return targetEnemyType; }
    public int getTargetCount() { return targetCount; }
    public int getCoinReward() { return coinReward; }
    public Item getItemReward() { return itemReward; }
    public boolean isRandomReward() { return RANDOM_REWARD.equals(questType); }
    /** True when defeating an enemy of `enemyType` counts toward this quest. */
    public boolean matches(String enemyType) { return targetEnemyType == null || targetEnemyType.equals(enemyType); }
}
