package com.aethra.entity;

import jakarta.persistence.*;

/** A hero class (Warrior, Mage, Healer, Rogue): table `classes`. Read-only reference data. */
@Entity
@Table(name = "classes")
public class ClassDef {
    @Id
    private Short id;
    @Column(nullable = false, length = 20)
    private String name;
    @Column(name = "base_hp", nullable = false)
    private int baseHp;                 // max_hp of a level-1 hero
    @Column(name = "hp_per_level", nullable = false)
    private int hpPerLevel;

    protected ClassDef() {}
    public ClassDef(Short id, String name, int baseHp, int hpPerLevel) {
        this.id = id; this.name = name; this.baseHp = baseHp; this.hpPerLevel = hpPerLevel;
    }
    public Short getId() { return id; }
    public String getName() { return name; }
    public int getBaseHp() { return baseHp; }
    public int getHpPerLevel() { return hpPerLevel; }
}
