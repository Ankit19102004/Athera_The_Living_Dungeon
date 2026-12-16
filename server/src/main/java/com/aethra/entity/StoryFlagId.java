package com.aethra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

/** Composite key of story_flags: (hero id, flag name). */
@Embeddable
public class StoryFlagId implements Serializable {
    @Column(name = "player_id")
    private Long heroId;
    @Column(name = "flag_key", length = 64)
    private String flagKey;

    protected StoryFlagId() {}
    public StoryFlagId(Long heroId, String flagKey) { this.heroId = heroId; this.flagKey = flagKey; }
    public Long getHeroId() { return heroId; }
    public String getFlagKey() { return flagKey; }

    @Override public boolean equals(Object o) {
        return o instanceof StoryFlagId f && Objects.equals(heroId, f.heroId) && Objects.equals(flagKey, f.flagKey);
    }
    @Override public int hashCode() { return Objects.hash(heroId, flagKey); }
}
