package com.aethra.entity;

import jakarta.persistence.*;

/**
 * One possible reward of a random_reward quest (table `quest_reward_table`):
 * either `coins` or an `item`, with a relative `weight` (a weight-3 reward is drawn three
 * times as often as a weight-1 reward).
 */
@Entity
@Table(name = "quest_reward_table")
public class RewardTableEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column(name = "reward_type", nullable = false, length = 5)
    private String rewardType;          // coins | item
    private Integer coins;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "item_id")
    private Item item;
    @Column(nullable = false)
    private int weight = 1;

    protected RewardTableEntry() {}
    public RewardTableEntry(String rewardType, Integer coins, Item item, int weight) {
        this.rewardType = rewardType; this.coins = coins; this.item = item; this.weight = weight;
    }
    public Integer getId() { return id; }
    public String getRewardType() { return rewardType; }
    public Integer getCoins() { return coins; }
    public Item getItem() { return item; }
    public int getWeight() { return weight; }
}
