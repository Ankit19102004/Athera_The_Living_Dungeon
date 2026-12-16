package com.aethra.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aethra.engine.EngineResponse;
import com.aethra.entity.Run;
import com.aethra.repository.RunRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Full-stack tests of the boss, endings, leaderboard and restart (real controllers, services, JPA on H2).
 * Covers: a whole run from floor 100 to "Hollow Victor" saving exactly one runs row, (e) leaderboard order,
 * (f) restart adds no second row, (g) boss 409 on floor 99.
 */
class BossAndLeaderboardApiTest extends AbstractApiTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired RunRepository runs;

    private long createHero(String name, String heroClass) throws Exception {
        String body = mvc.perform(post("/api/heroes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"gender\":\"female\",\"heroClass\":\"" + heroClass + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private void moveTo(long heroId, int floor) {
        jdbc.update("update players set current_floor = ? where id = ?", floor, heroId);
    }

    private String boss(long heroId, String power) throws Exception {
        return mvc.perform(post("/api/heroes/" + heroId + "/boss/battles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"power\":\"" + power + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private long runCount(long heroId) {
        return jdbc.queryForObject("select count(*) from runs where hero_id = ?", Long.class, heroId);
    }

    /** Saves a finished run directly (a real hero row plus a runs row), for the ranking tests. */
    private void finishedRun(String name, boolean won, int floor, long seconds, int level) throws Exception {
        long id = createHero(name, "Mage");
        runs.save(runOf(id, name, won, floor, seconds, level));
    }

    private Run runOf(long id, String name, boolean won, int floor, long seconds, int level) {
        var hero = new com.aethra.entity.Hero(name, "female", new com.aethra.entity.ClassDef((short) 2, "Mage", 40, 10));
        hero.setId(id); hero.setLevel(level); hero.setCurrentFloor(floor);
        Instant start = Instant.parse("2030-01-01T00:00:00Z");
        Run r = new Run(hero, start);
        r.finish(hero, won ? "Hollow Victor" : "Lost Crown", won, start.plusSeconds(seconds));
        return r;
    }

    @Test
    void bossEndpointsAnswer409OnFloor99() throws Exception {                           // (g)
        long id = createHero("Aria", "Warrior");
        moveTo(id, 99);
        mvc.perform(get("/api/heroes/" + id + "/boss")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("NOT_ON_BOSS_FLOOR"));
        mvc.perform(post("/api/heroes/" + id + "/boss/battles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"power\":\"Slash\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("NOT_ON_BOSS_FLOOR"));
    }

    @Test
    void bossStatusShowsPercentAndMovesButNoExactHp() throws Exception {
        long id = createHero("Aria", "Warrior");
        moveTo(id, 100);
        mvc.perform(get("/api/heroes/" + id + "/boss")).andExpect(status().isOk())
                .andExpect(jsonPath("$.phase").value(1)).andExpect(jsonPath("$.bossHpPercent").value(100))
                .andExpect(jsonPath("$.moves", hasSize(2)))                              // Hollow Storm is not visible yet
                .andExpect(jsonPath("$.bossHp").doesNotExist())
                .andExpect(jsonPath("$.moves[1].name").value("Hollow Gaze"))
                .andExpect(jsonPath("$.moves[1].unguardable").value(true));
    }

    @Test
    void aFullRunFromFloor100ToHollowVictorSavesOneRun() throws Exception {
        long id = createHero("Aria", "Warrior");
        moveTo(id, 100);
        mvc.perform(get("/api/heroes/" + id + "/ending")).andExpect(status().isConflict())      // not over: no ending yet
                .andExpect(jsonPath("$.error").value("RUN_NOT_FINISHED"));
        mvc.perform(get("/api/leaderboard/me").param("heroId", String.valueOf(id))).andExpect(status().isNotFound());

        // turn 1: boss 500 -> 300, the boss answers
        engine.enqueue(new EngineResponse(10, 0, 60, 300, "Aria slashes Hollow King for 10."))
              .enqueue(new EngineResponse(8, 0, 300, 52, "Hollow King uses Dragon Breath on Aria for 8."));
        String t1 = boss(id, "Slash");
        assertThat((String) JsonPath.read(t1, "$.status")).isEqualTo("ongoing");
        assertThat((Integer) JsonPath.read(t1, "$.bossHpPercent")).isEqualTo(60);
        assertThat((Object) JsonPath.read(t1, "$.ending")).isNull();

        // turn 2: boss 300 -> 240 (<= 50%): phase 2 starts, saved at once
        engine.enqueue(new EngineResponse(12, 0, 52, 240, "Aria strikes Hollow King for 12."))
              .enqueue(new EngineResponse(26, 0, 240, 30, "Hollow King uses Hollow Storm on Aria for 26."));
        String t2 = boss(id, "Power Strike");
        assertThat((String) JsonPath.read(t2, "$.status")).isEqualTo("phase_changed");
        assertThat((Integer) JsonPath.read(t2, "$.phase")).isEqualTo(2);
        assertThat(jdbc.queryForObject("select phase from boss_state where hero_id = ?", Integer.class, id)).isEqualTo(2);
        mvc.perform(get("/api/heroes/" + id + "/boss")).andExpect(jsonPath("$.phase").value(2))
                .andExpect(jsonPath("$.moves", hasSize(3)));

        // turn 3: still phase 2, not "phase_changed" again
        engine.enqueue(new EngineResponse(9, 0, 30, 231, "hit")).enqueue(new EngineResponse(5, 0, 231, 25, "breath"));
        assertThat((String) JsonPath.read(boss(id, "Whirlwind"), "$.status")).isEqualTo("ongoing");

        // turn 4: the killing blow
        engine.enqueue(new EngineResponse(231, 0, 25, 0, "Aria slashes Hollow King for 231."));
        String win = boss(id, "Slash");
        assertThat((String) JsonPath.read(win, "$.status")).isEqualTo("won");
        assertThat((String) JsonPath.read(win, "$.ending")).isEqualTo("Hollow Victor");
        assertThat((Integer) JsonPath.read(win, "$.run.totalTurns")).isEqualTo(4);
        assertThat((Boolean) JsonPath.read(win, "$.run.won")).isTrue();

        // exactly one runs row, the ending is readable now, the leaderboard has the run
        assertThat(runCount(id)).isEqualTo(1);
        mvc.perform(get("/api/heroes/" + id + "/ending")).andExpect(status().isOk())
                .andExpect(jsonPath("$.ending").value("Hollow Victor"))
                .andExpect(jsonPath("$.run.heroName").value("Aria"));
        mvc.perform(get("/api/leaderboard/me").param("heroId", String.valueOf(id))).andExpect(status().isOk())
                .andExpect(jsonPath("$.ending").value("Hollow Victor")).andExpect(jsonPath("$.turns").value(4));

        // a finished run cannot fight again
        mvc.perform(post("/api/heroes/" + id + "/boss/battles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"power\":\"Slash\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("RUN_FINISHED"));
        assertThat(runCount(id)).isEqualTo(1);
    }

    @Test
    void leaderboardRanksWinsFirstThenFloorThenFasterTimeThenLevel() throws Exception {      // (e)
        jdbc.update("delete from runs");
        finishedRun("LostHigh", false, 100, 10, 50);      // a loss, even a fast one, ranks below every win
        finishedRun("WinSlow", true, 100, 900, 20);
        finishedRun("WinFast", true, 100, 300, 20);
        finishedRun("WinFastHigherLevel", true, 100, 300, 30);
        finishedRun("LostLowFloor", false, 40, 5, 10);

        mvc.perform(get("/api/leaderboard").param("limit", "10")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].heroName").value("WinFastHigherLevel"))
                .andExpect(jsonPath("$[0].rank").value(1))
                .andExpect(jsonPath("$[1].heroName").value("WinFast"))
                .andExpect(jsonPath("$[2].heroName").value("WinSlow"))
                .andExpect(jsonPath("$[3].heroName").value("LostHigh"))
                .andExpect(jsonPath("$[4].heroName").value("LostLowFloor"))
                .andExpect(jsonPath("$[4].rank").value(5))
                .andExpect(jsonPath("$[0].coins").doesNotExist())                             // no private fields
                .andExpect(jsonPath("$[0].inventory").doesNotExist());
        mvc.perform(get("/api/leaderboard").param("limit", "2")).andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/leaderboard")).andExpect(status().isOk());                      // default limit 10
        mvc.perform(get("/api/leaderboard").param("limit", "51")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        mvc.perform(get("/api/leaderboard").param("limit", "0")).andExpect(status().isBadRequest());
    }

    @Test
    void myRankIsComputedAmongAllFinishedRuns() throws Exception {
        jdbc.update("delete from runs");
        finishedRun("A", true, 100, 300, 20);
        long b = createHero("B", "Mage");
        runs.save(runOf(b, "B", false, 100, 400, 20));
        mvc.perform(get("/api/leaderboard/me").param("heroId", String.valueOf(b))).andExpect(status().isOk())
                .andExpect(jsonPath("$.rank").value(2)).andExpect(jsonPath("$.heroName").value("B"));
    }

    @Test
    void restartingAFinishedRunAddsNoSecondLeaderboardRow() throws Exception {            // (f)
        jdbc.update("delete from runs");
        long id = createHero("Rin", "Warrior");
        moveTo(id, 100);
        engine.enqueue(new EngineResponse(600, 0, 45, 0, "Rin slashes Hollow King for 600."));
        boss(id, "Slash");
        assertThat(runCount(id)).isEqualTo(1);

        String restart = mvc.perform(post("/api/heroes/" + id + "/restart")).andExpect(status().isOk())
                .andExpect(jsonPath("$.newHeroId").isNumber()).andReturn().getResponse().getContentAsString();
        long newId = ((Number) JsonPath.read(restart, "$.newHeroId")).longValue();
        mvc.perform(post("/api/heroes/" + id + "/restart")).andExpect(status().isOk());      // a second click is harmless

        assertThat(runCount(id)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from runs where finished_at is not null", Long.class)).isEqualTo(1);
        mvc.perform(get("/api/leaderboard")).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/heroes/" + newId)).andExpect(jsonPath("$.name").value("Rin"))
                .andExpect(jsonPath("$.heroClass").value("Warrior")).andExpect(jsonPath("$.level").value(1))
                .andExpect(jsonPath("$.currentFloor").value(1));
    }

    @Test
    void restartingAnUnfinishedRunClosesItAsAbandonedOnce() throws Exception {
        jdbc.update("delete from runs");
        long id = createHero("Tam", "Warrior");
        engine.enqueue(new EngineResponse(7, 0, 60, 9, "hit")).enqueue(new EngineResponse(3, 0, 9, 57, "splash"));
        mvc.perform(post("/api/heroes/" + id + "/battles").contentType(MediaType.APPLICATION_JSON).content("{\"power\":\"Slash\"}"))
                .andExpect(status().isOk());
        assertThat(runCount(id)).isEqualTo(1);                                               // started at the first battle

        mvc.perform(post("/api/heroes/" + id + "/restart")).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select ending from runs where hero_id = ?", String.class, id)).isEqualTo("Abandoned");
        assertThat(runCount(id)).isEqualTo(1);
        mvc.perform(post("/api/heroes/" + id + "/restart")).andExpect(status().isOk());
        assertThat(runCount(id)).isEqualTo(1);
    }

    @Test
    void restartOfAnUnknownHeroIs404() throws Exception {
        mvc.perform(post("/api/heroes/999999/restart")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("HERO_NOT_FOUND"));
    }
}
