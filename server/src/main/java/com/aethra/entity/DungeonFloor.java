package com.aethra.entity;

import jakarta.persistence.*;

/** One floor of the dungeon (table `dungeon_floors`): which enemy lives there and its stats. */
@Entity
@Table(name = "dungeon_floors")
public class DungeonFloor {
    @Id
    @Column(name = "floor_number")
    private Integer floorNumber;
    @Column(name = "enemy_type", nullable = false, length = 10)
    private String enemyType;            // slime | skeleton | demon | dragon | boss
    @Column(name = "enemy_name", nullable = false, length = 60)
    private String enemyName;
    @Column(name = "enemy_hp", nullable = false)
    private int enemyHp;
    @Column(name = "enemy_power_name", nullable = false, length = 40)
    private String enemyPowerName;
    @Column(name = "enemy_power_value", nullable = false)
    private int enemyPowerValue;
    @Column(name = "enemy_power_cooldown", nullable = false)
    private int enemyPowerCooldown;
    @Column(name = "xp_reward", nullable = false)
    private int xpReward;
    @Column(name = "coin_reward", nullable = false)
    private int coinReward;

    protected DungeonFloor() {}
    public DungeonFloor(int floorNumber, String enemyType, String enemyName, int enemyHp,
                        String enemyPowerName, int enemyPowerValue, int xpReward, int coinReward) {
        this.floorNumber = floorNumber; this.enemyType = enemyType; this.enemyName = enemyName;
        this.enemyHp = enemyHp; this.enemyPowerName = enemyPowerName; this.enemyPowerValue = enemyPowerValue;
        this.xpReward = xpReward; this.coinReward = coinReward;
    }
    public Integer getFloorNumber() { return floorNumber; }
    public String getEnemyType() { return enemyType; }
    public String getEnemyName() { return enemyName; }
    public int getEnemyHp() { return enemyHp; }
    public String getEnemyPowerName() { return enemyPowerName; }
    public int getEnemyPowerValue() { return enemyPowerValue; }
    public int getEnemyPowerCooldown() { return enemyPowerCooldown; }
    public int getXpReward() { return xpReward; }
    public int getCoinReward() { return coinReward; }
    public boolean isBoss() { return "boss".equals(enemyType); }
}
