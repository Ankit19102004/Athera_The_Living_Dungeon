package com.aethra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;

/** A story flag a hero has earned (table `story_flags`). Only the server creates these rows. */
@Entity
@Table(name = "story_flags")
public class StoryFlag {
    @EmbeddedId
    private StoryFlagId id;
    @Column(name = "flag_value", nullable = false)
    private boolean value = true;
    @Column(name = "set_at", nullable = false)
    private Instant setAt;

    protected StoryFlag() {}
    public StoryFlag(Long heroId, String flagKey, Instant setAt) {
        this.id = new StoryFlagId(heroId, flagKey); this.setAt = setAt;
    }
    public StoryFlagId getId() { return id; }
    public boolean isValue() { return value; }
    public Instant getSetAt() { return setAt; }
}
