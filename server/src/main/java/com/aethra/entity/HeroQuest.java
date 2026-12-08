package com.aethra.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * A quest a hero has accepted (table `player_quests`): status "active" or "done" and how many
 * matching enemies were defeated so far (`progress`). A hero can hold each quest only once.
 */
@Entity
@Table(name = "player_quests")
public class HeroQuest {
    public static final String ACTIVE = "active";
    public static final String DONE = "done";

    @EmbeddedId
    private HeroQuestId id;
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @MapsId("questId")
    @JoinColumn(name = "quest_id")
    private Quest quest;
    @Column(nullable = false, length = 6)
    private String status = ACTIVE;
    @Column(nullable = false)
    private int progress = 0;
    @Column(name = "accepted_at", insertable = false, updatable = false)   // database default now()
    private Instant acceptedAt;
    @Column(name = "completed_at")
    private Instant completedAt;

    protected HeroQuest() {}
    public HeroQuest(Long heroId, Quest quest) {
        this.id = new HeroQuestId(heroId, quest.getId());
        this.quest = quest;
    }

    public HeroQuestId getId() { return id; }
    public Quest getQuest() { return quest; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getProgress() { return progress; }
    public void setProgress(int progress) { this.progress = progress; }
    public Instant getAcceptedAt() { return acceptedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
    public boolean isActive() { return ACTIVE.equals(status); }
}
