package com.aethra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

/** Composite primary key of `class_powers`. */
@Embeddable
public class ClassPowerId implements Serializable {
    @Column(name = "class_id")
    private Short classId;
    @Column(name = "power_id")
    private Integer powerId;

    protected ClassPowerId() {}
    public ClassPowerId(Short classId, Integer powerId) { this.classId = classId; this.powerId = powerId; }
    public Short getClassId() { return classId; }
    public Integer getPowerId() { return powerId; }
    @Override public boolean equals(Object o) {
        return o instanceof ClassPowerId c && Objects.equals(classId, c.classId) && Objects.equals(powerId, c.powerId);
    }
    @Override public int hashCode() { return Objects.hash(classId, powerId); }
}
