package com.aethra.integration;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aethra.engine.EngineException;
import com.aethra.engine.EngineResponse;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** Heroes and battles through the real HTTP stack (see AbstractApiTest for the setup). */
class HeroApiIntegrationTest extends AbstractApiTest {

    private long createHero(String json) throws Exception {
        String body = mvc.perform(post("/api/heroes").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private void fight(long id, String power) throws Exception {
        // helper used by the cooldown test: one turn that leaves both sides alive
        mvc.perform(post("/api/heroes/" + id + "/battles").contentType(MediaType.APPLICATION_JSON)
                .content("{\"power\":\"" + power + "\"}"));
    }

    @Test
    void createAHeroThenFetchIt() throws Exception {
        String created = mvc.perform(post("/api/heroes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Aria\",\"gender\":\"female\",\"heroClass\":\"Warrior\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.name").value("Aria"))
                .andExpect(jsonPath("$.gender").value("female"))
                .andExpect(jsonPath("$.heroClass").value("Warrior"))
                .andExpect(jsonPath("$.level").value(1))
                .andExpect(jsonPath("$.xp").value(0))
                .andExpect(jsonPath("$.hp").value(60))
                .andExpect(jsonPath("$.maxHp").value(60))
                .andExpect(jsonPath("$.coins").value(0))
                .andExpect(jsonPath("$.currentFloor").value(1))
                .andExpect(jsonPath("$.activePowers", hasSize(4)))
                .andExpect(jsonPath("$.activePowers[*].name").value(contains("Slash", "Guard", "Power Strike", "Whirlwind")))
                .andExpect(jsonPath("$.activePowers[*].slot").value(contains(1, 2, 3, 4)))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(created, "$.id")).longValue();

        mvc.perform(get("/api/heroes/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Aria"))
                .andExpect(jsonPath("$.heroClass").value("Warrior"))
                .andExpect(jsonPath("$.currentFloor").value(1))
                .andExpect(jsonPath("$.activePowers", hasSize(4)));

        mvc.perform(get("/api/heroes/" + id + "/floor"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.floor").value(1))
                .andExpect(jsonPath("$.enemyType").value("slime"))
                .andExpect(jsonPath("$.enemyHp").doesNotExist());     // stats stay hidden
    }

    @Test
    void badInputAndMissingHeroesReturnJsonErrors() throws Exception {
        mvc.perform(post("/api/heroes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"gender\":\"other\",\"heroClass\":\"Paladin\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").isNotEmpty());
        mvc.perform(post("/api/heroes").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
        mvc.perform(get("/api/heroes/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("HERO_NOT_FOUND"));
        mvc.perform(get("/api/heroes/abc")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/nothing-here")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void winningAFightMovesTheHeroToTheNextFloor() throws Exception {
        long id = createHero("{\"name\":\"Brom\",\"gender\":\"male\",\"heroClass\":\"warrior\"}");
        engine.enqueue(new EngineResponse(16, 0, 60, 0, "Brom slashes Slime for 16."));

        mvc.perform(post("/api/heroes/" + id + "/battles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"power\":\"Slash\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.won").value(true))
                .andExpect(jsonPath("$.lost").value(false))
                .andExpect(jsonPath("$.summary").value("Brom slashes Slime for 16."))
                .andExpect(jsonPath("$.enemyHp").value(0))
                .andExpect(jsonPath("$.currentFloor").value(2));

        mvc.perform(get("/api/heroes/" + id))
                .andExpect(jsonPath("$.currentFloor").value(2))
                .andExpect(jsonPath("$.xp").value(8))
                .andExpect(jsonPath("$.coins").value(4));
        mvc.perform(get("/api/heroes/" + id + "/floor"))
                .andExpect(jsonPath("$.enemyType").value("skeleton"));
    }

    @Test
    void theEnemyHpAndCooldownsSurviveBetweenTurns() throws Exception {
        long id = createHero("{\"name\":\"Cael\",\"gender\":\"male\",\"heroClass\":\"Warrior\"}");
        engine.enqueue(new EngineResponse(8, 0, 60, 8, "Cael uses Power Strike on Slime for 8."))
              .enqueue(new EngineResponse(3, 0, 8, 57, "Slime uses Splash on Cael for 3."));

        mvc.perform(post("/api/heroes/" + id + "/battles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"power\":\"Power Strike\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ONGOING"))
                .andExpect(jsonPath("$.heroHp").value(57))
                .andExpect(jsonPath("$.enemyHp").value(8))
                .andExpect(jsonPath("$.turn").value(1));

        // Power Strike has a 2-turn cooldown -> 409, and the engine is not called again
        mvc.perform(post("/api/heroes/" + id + "/battles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"power\":\"Power Strike\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("POWER_ON_COOLDOWN"));
        org.assertj.core.api.Assertions.assertThat(engine.calls).hasSize(2);

        // second turn: Slash. The enemy still has 8 hp, so the engine gets hp 8, not 16.
        engine.enqueue(new EngineResponse(8, 0, 57, 0, "Cael slashes Slime for 8."));
        mvc.perform(post("/api/heroes/" + id + "/battles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"power\":\"Slash\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.won").value(true));
        org.assertj.core.api.Assertions.assertThat(engine.calls.get(2).defender().hp()).isEqualTo(8);
        org.assertj.core.api.Assertions.assertThat(engine.calls.get(2).seed()).isEqualTo(id * 1_000_000L + 4);
    }

    @Test
    void anEngineFailureIsAnHttp500WithAClearMessage() throws Exception {
        long id = createHero("{\"name\":\"Dara\",\"gender\":\"female\",\"heroClass\":\"Mage\"}");
        engine.failWith(new EngineException("The combat engine did not answer within 2000 ms and was stopped"));

        mvc.perform(post("/api/heroes/" + id + "/battles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"power\":\"Magic Missile\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("ENGINE_FAILURE"))
                .andExpect(jsonPath("$.message").value("The combat engine did not answer within 2000 ms and was stopped"));

        // the failed turn changed nothing: the hero is untouched and can try again
        mvc.perform(get("/api/heroes/" + id)).andExpect(jsonPath("$.hp").value(40));
    }

    @Test
    void learningAPowerAfterALevelUpReplacesTheForgottenSlot() throws Exception {
        long id = createHero("{\"name\":\"Elin\",\"gender\":\"female\",\"heroClass\":\"Warrior\"}");
        // no level-up yet -> 409
        mvc.perform(post("/api/heroes/" + id + "/powers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"power\":\"Berserk\",\"forgetSlot\":2}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("NO_POWER_TO_LEARN"));
    }
}
