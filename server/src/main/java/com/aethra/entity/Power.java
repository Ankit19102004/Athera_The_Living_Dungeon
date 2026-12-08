package com.aethra.entity;

import jakarta.persistence.*;

/** A power (table `powers`): type is damage / heal / guard; value and cooldown as in the engine. */
@Entity
@Table(name = "powers")
public class Power {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column(nullable = false, length = 40)
    private String name;
    @Column(nullable = false, length = 6)
    private String type;
    @Column(name = "value", nullable = false)
    private int value;          // damage / healing amount, or % blocked for a guard
    @Column(nullable = false)
    private int cooldown;       // turns before it can be used again

    protected Power() {}
    public Power(String name, String type, int value, int cooldown) {
        this.name = name; this.type = type; this.value = value; this.cooldown = cooldown;
    }
    public Integer getId() { return id; }
    public String getName() { return name; }
    public String getType() { return type; }
    public int getValue() { return value; }
    public int getCooldown() { return cooldown; }
}
