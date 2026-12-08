package com.aethra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

/** Composite primary key of `player_quests`: (hero, quest). */
@Embeddable
public class HeroQuestId implements Serializable {
    @Column(name = "player_id")
    private Long heroId;
    @Column(name = "quest_id")
    private Integer questId;

    protected HeroQuestId() {}
    public HeroQuestId(Long heroId, Integer questId) { this.heroId = heroId; this.questId = questId; }
    public Long getHeroId() { return heroId; }
    public Integer getQuestId() { return questId; }
    @Override public boolean equals(Object o) {
        return o instanceof HeroQuestId q && Objects.equals(heroId, q.heroId) && Objects.equals(questId, q.questId);
    }
    @Override public int hashCode() { return Objects.hash(heroId, questId); }
}
