package com.aethra.entity;

import jakarta.persistence.*;
import java.time.Duration;
import java.time.Instant;

/**
 * One run of one hero (table `runs`, UNIQUE hero_id): created at the hero's first battle and
 * finished exactly once (boss won/lost, or the player restarted). Only finished runs reach the leaderboard.
 */
@Entity
@Table(name = "runs")
public class Run {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "hero_id", nullable = false, unique = true)
    private Long heroId;
    @Column(name = "hero_name", nullable = false, length = 40)
    private String heroName;
    @Column(name = "hero_class", nullable = false, length = 10)
    private String heroClass;
    @Column(nullable = false)
    private int level = 1;
    @Column(name = "floor_reached", nullable = false)
    private int floorReached = 1;
    @Column(length = 20)
    private String ending;
    @Column(nullable = false)
    private boolean won;
    @Column(name = "total_turns", nullable = false)
    private int totalTurns;
    @Column(name = "started_at", nullable = false)
    private Instant startedAt;
    @Column(name = "finished_at")
    private Instant finishedAt;
    @Column(name = "duration_seconds")
    private Long durationSeconds;

    protected Run() {}
    public Run(Hero hero, Instant startedAt) {
        this.heroId = hero.getId(); this.heroName = hero.getName(); this.heroClass = hero.getHeroClass();
        this.level = hero.getLevel(); this.floorReached = hero.getCurrentFloor(); this.startedAt = startedAt;
    }

    public boolean isFinished() { return finishedAt != null; }
    public void addTurn() { totalTurns++; }

    /** Closes the run with a snapshot of the hero. The caller makes sure this happens only once. */
    public void finish(Hero hero, String ending, boolean won, Instant now) {
        this.level = hero.getLevel(); this.floorReached = hero.getCurrentFloor();
        this.ending = ending; this.won = won; this.finishedAt = now;
        this.durationSeconds = Math.max(0, Duration.between(startedAt, now).getSeconds());
    }

    public Long getId() { return id; }
    public Long getHeroId() { return heroId; }
    public String getHeroName() { return heroName; }
    public String getHeroClass() { return heroClass; }
    public int getLevel() { return level; }
    public int getFloorReached() { return floorReached; }
    public String getEnding() { return ending; }
    public boolean isWon() { return won; }
    public int getTotalTurns() { return totalTurns; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public Long getDurationSeconds() { return durationSeconds; }
}
