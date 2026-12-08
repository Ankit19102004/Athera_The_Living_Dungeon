package com.aethra.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.aethra.entity.Quest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Tests of the pure daily-quest function: same date = same quest, a new quest each day. */
class DailyQuestSelectorTest {
    private static List<Quest> creators(int n) {
        List<Quest> list = new ArrayList<>();
        for (int i = 1; i <= n; i++) list.add(new Quest(i, "Quest " + i, "NPC", Quest.CREATOR, "slime", 1, 10, null));
        return list;
    }

    @Test
    void theSameDateAlwaysGivesTheSameQuest() {
        List<Quest> quests = creators(10);
        LocalDate date = LocalDate.of(2026, 12, 8);

        Quest first = DailyQuestSelector.select(date, quests).orElseThrow();
        for (int i = 0; i < 50; i++)
            assertThat(DailyQuestSelector.select(date, quests).orElseThrow()).isSameAs(first);
    }

    @Test
    void theOrderOfTheInputListDoesNotMatter() {
        List<Quest> quests = creators(10);
        List<Quest> shuffled = new ArrayList<>(quests);
        Collections.reverse(shuffled);
        LocalDate date = LocalDate.of(2026, 3, 1);

        assertThat(DailyQuestSelector.select(date, shuffled).orElseThrow().getId())
                .isEqualTo(DailyQuestSelector.select(date, quests).orElseThrow().getId());
    }

    @Test
    void theQuestChangesEveryDayAndCyclesThroughAllCreatorQuests() {
        List<Quest> quests = creators(10);
        LocalDate start = LocalDate.of(2026, 12, 1);

        Set<Integer> seen = new HashSet<>();
        for (int day = 0; day < 10; day++) {
            Quest today = DailyQuestSelector.select(start.plusDays(day), quests).orElseThrow();
            Quest tomorrow = DailyQuestSelector.select(start.plusDays(day + 1), quests).orElseThrow();
            assertThat(tomorrow.getId()).isNotEqualTo(today.getId());
            seen.add(today.getId());
        }
        assertThat(seen).hasSize(10);                                       // every quest gets its day
        assertThat(DailyQuestSelector.select(start.plusDays(10), quests).orElseThrow().getId())
                .isEqualTo(DailyQuestSelector.select(start, quests).orElseThrow().getId());   // period = 10 days
    }

    @Test
    void worksForDatesBeforeTheEpochAndWithASingleQuest() {
        assertThat(DailyQuestSelector.indexFor(LocalDate.of(1960, 1, 1), 10)).isBetween(0, 9);
        assertThat(DailyQuestSelector.select(LocalDate.of(2026, 1, 1), creators(1)).orElseThrow().getId()).isEqualTo(1);
    }

    @Test
    void noCreatorQuestsMeansNoDailyQuest() {
        assertThat(DailyQuestSelector.select(LocalDate.of(2026, 1, 1), List.of())).isEmpty();
    }
}
