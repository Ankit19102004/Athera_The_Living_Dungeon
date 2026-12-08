package com.aethra.entity;

import jakarta.persistence.*;

/** A player's hero: table `players`. Game rules live in the services, not here. */
@Entity
@Table(name = "players")
public class Hero {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 40)
    private String name;
    @Column(nullable = false, length = 6)
    private String gender;                       // "male" | "female"
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "class_id", nullable = false)
    private ClassDef classDef;
    @Column(nullable = false)
    private int level = 1;
    @Column(nullable = false)
    private int xp = 0;
    @Column(name = "max_hp", nullable = false)
    private int maxHp;
    @Column(nullable = false)
    private int hp;
    @Column(nullable = false)
    private int coins = 0;
    @Column(name = "current_floor", nullable = false)
    private int currentFloor = 1;
    /** Level-ups whose new power has not been learned yet. */
    @Column(name = "pending_power_picks", nullable = false)
    private int pendingPowerPicks = 0;

    protected Hero() {}
    public Hero(String name, String gender, ClassDef classDef) {
        this.name = name; this.gender = gender; this.classDef = classDef;
        this.maxHp = classDef.getBaseHp();
        this.hp = this.maxHp;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public String getGender() { return gender; }
    public ClassDef getClassDef() { return classDef; }
    public String getHeroClass() { return classDef.getName(); }
    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }
    public int getXp() { return xp; }
    public void setXp(int xp) { this.xp = xp; }
    public int getMaxHp() { return maxHp; }
    public void setMaxHp(int maxHp) { this.maxHp = maxHp; }
    public int getHp() { return hp; }
    public void setHp(int hp) { this.hp = hp; }
    public int getCoins() { return coins; }
    public void setCoins(int coins) { this.coins = Math.max(0, coins); }   // coins never go below 0
    public int getCurrentFloor() { return currentFloor; }
    public void setCurrentFloor(int currentFloor) { this.currentFloor = currentFloor; }
    public int getPendingPowerPicks() { return pendingPowerPicks; }
    public void setPendingPowerPicks(int n) { this.pendingPowerPicks = n; }
}
