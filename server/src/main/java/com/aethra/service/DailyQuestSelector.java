package com.aethra.service;

import com.aethra.entity.Quest;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Picks the daily quest. A pure function of the date and the list of creator quests:
 * the quests (sorted by id) are used in rotation, one per calendar day, so every hero sees the
 * same daily quest on the same date and it changes at midnight.
 */
public final class DailyQuestSelector {
    private DailyQuestSelector() {}

    /** Index of the daily quest among `size` quests on `date`. */
    public static int indexFor(LocalDate date, int size) {
        return (int) Math.floorMod(date.toEpochDay(), (long) size);
    }

    public static Optional<Quest> select(LocalDate date, List<Quest> creatorQuests) {
        if (creatorQuests.isEmpty()) return Optional.empty();
        List<Quest> sorted = creatorQuests.stream()
                .sorted(Comparator.comparing(Quest::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        return Optional.of(sorted.get(indexFor(date, sorted.size())));
    }
}
