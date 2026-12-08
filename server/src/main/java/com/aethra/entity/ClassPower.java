package com.aethra.entity;

import jakarta.persistence.*;

/** One row of `class_powers`: a power that belongs to a class's pool of 8. */
@Entity
@Table(name = "class_powers")
public class ClassPower {
    @EmbeddedId
    private ClassPowerId id;
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @MapsId("powerId")
    @JoinColumn(name = "power_id")
    private Power power;

    protected ClassPower() {}
    public ClassPowerId getId() { return id; }
    public Power getPower() { return power; }
}
