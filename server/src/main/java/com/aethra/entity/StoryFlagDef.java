package com.aethra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** The definition of a story flag (table `story_flags_def`): the only flags the server may set. */
@Entity
@Table(name = "story_flags_def")
public class StoryFlagDef {
    @Id
    @Column(length = 64)
    private String name;
    @Column(nullable = false)
    private String description = "";

    protected StoryFlagDef() {}
    public StoryFlagDef(String name, String description) { this.name = name; this.description = description; }
    public String getName() { return name; }
    public String getDescription() { return description; }
}
