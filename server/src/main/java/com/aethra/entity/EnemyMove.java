package com.aethra.entity;

import jakarta.persistence.*;

/**
 * One move an enemy type can use (table `enemy_moves`). The boss moves are rows with
 * enemy_type = 'boss'; their power values live in the database, not in the code.
 */
@Entity
@Table(name = "enemy_moves")
public class EnemyMove {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column(name = "enemy_type", nullable = false, length = 10)
    private String enemyType;
    @Column(nullable = false, length = 40)
    private String name;
    @Column(name = "power_type", nullable = false, length = 6)
    private String powerType = "damage";
    @Column(name = "power_value", nullable = false)
    private int powerValue;
    @Column(nullable = false)
    private int cooldown;
    @Column(name = "min_phase", nullable = false)
    private int minPhase = 1;
    @Column(name = "ignores_guard", nullable = false)
    private boolean ignoresGuard;
    @Column(nullable = false)
    private boolean visible = true;
    @Column(nullable = false)
    private int weight = 1;

    protected EnemyMove() {}
    public EnemyMove(String enemyType, String name, int powerValue, int cooldown, int minPhase,
                     boolean ignoresGuard, boolean visible, int weight) {
        this.enemyType = enemyType; this.name = name; this.powerValue = powerValue; this.cooldown = cooldown;
        this.minPhase = minPhase; this.ignoresGuard = ignoresGuard; this.visible = visible; this.weight = weight;
    }

    public Integer getId() { return id; }
    public String getEnemyType() { return enemyType; }
    public String getName() { return name; }
    public String getPowerType() { return powerType; }
    public int getPowerValue() { return powerValue; }
    public int getCooldown() { return cooldown; }
    public int getMinPhase() { return minPhase; }
    public boolean isIgnoresGuard() { return ignoresGuard; }
    public boolean isVisible() { return visible; }
    public int getWeight() { return weight; }
}
