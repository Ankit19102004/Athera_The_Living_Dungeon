package com.aethra.integration;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aethra.engine.EngineResponse;
import com.aethra.entity.Hero;
import com.aethra.repository.HeroRepository;
import com.aethra.service.DailyQuestSelector;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/**
 * The store, inventory, quests and loot through the real HTTP stack (H2 + fake engine):
 * buy / sell / potion rules, the limit of 3 active quests, and a won fight that advances
 * quests and pays their rewards in the same call.
 */
class StoreAndQuestApiIntegrationTest extends AbstractApiTest {
    @Autowired HeroRepository heroRepository;

    private long createHero(String name) throws Exception {
        String body = mvc.perform(post("/api/heroes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"gender\":\"female\",\"heroClass\":\"Warrior\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    /** Test helper: change the hero straight in the database (there is no endpoint that gives free coins). */
    private void setHero(long id, int coins, int hp) {
        Hero h = heroRepository.findById(id).orElseThrow();
        h.setCoins(coins);
        h.setHp(hp);
        heroRepository.save(h);
    }

    private int itemId(String name) throws Exception {
        String body = mvc.perform(get("/api/store/items")).andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(body, "$[?(@.name=='" + name + "')].id");
        return ids.get(0);
    }

    private int questId(long heroId, String title) throws Exception {
        String body = mvc.perform(get("/api/quests").param("heroId", String.valueOf(heroId)))
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(body, "$.quests[?(@.title=='" + title + "')].id");
        return ids.get(0);
    }

    private void accept(long heroId, int questId) throws Exception {
        mvc.perform(post("/api/heroes/" + heroId + "/quests/" + questId + "/accept")).andExpect(status().isOk());
    }

    private void winOneFight(long heroId) throws Exception {
        engine.enqueue(new EngineResponse(99, 0, 60, 0, "The hero wins."));
        mvc.perform(post("/api/heroes/" + heroId + "/battles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"power\":\"Slash\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.won").value(true));
    }

    // ---- store -------------------------------------------------------------------------

    @Test
    void theStoreListsItemsWithPriceAndEffect() throws Exception {
        mvc.perform(get("/api/store/items"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[?(@.name=='Health Potion')].price").value(25))
                .andExpect(jsonPath("$[?(@.name=='Health Potion')].sellPrice").value(12))
                .andExpect(jsonPath("$[?(@.name=='Health Potion')].effectType").value("heal_hp"))
                .andExpect(jsonPath("$[?(@.name=='Health Potion')].effectValue").value(30))
                .andExpect(jsonPath("$[?(@.name=='Health Potion')].creative").value(false));
    }

    @Test
    void buySellAndDrinkAPotion() throws Exception {
        long id = createHero("Merchant");
        int potion = itemId("Health Potion"), sword = itemId("Rusty Sword");
        setHero(id, 60, 60);
        String body = "{\"itemId\":%d}";

        // cannot afford the Elixir of Life (120 coins) -> 402
        mvc.perform(post("/api/heroes/" + id + "/store/buy").contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(body, itemId("Elixir of Life"))))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.error").value("INSUFFICIENT_COINS"));

        // buy two potions: 60 - 25 - 25 = 10 coins, quantity 2
        for (int i = 0; i < 2; i++)
            mvc.perform(post("/api/heroes/" + id + "/store/buy").contentType(MediaType.APPLICATION_JSON)
                    .content(String.format(body, potion))).andExpect(status().isOk());
        mvc.perform(get("/api/heroes/" + id + "/inventory"))
                .andExpect(jsonPath("$.coins").value(10))
                .andExpect(jsonPath("$.inventory", hasSize(1)))
                .andExpect(jsonPath("$.inventory[0].name").value("Health Potion"))
                .andExpect(jsonPath("$.inventory[0].quantity").value(2));

        // at full hp a potion is refused (409) and kept
        mvc.perform(post("/api/heroes/" + id + "/potions/" + potion + "/use"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("HERO_AT_FULL_HP"));

        // hurt hero: 10 hp + 30 = 40; one potion is used up
        setHero(id, 10, 10);
        mvc.perform(post("/api/heroes/" + id + "/potions/" + potion + "/use"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.healed").value(30))
                .andExpect(jsonPath("$.hp").value(40))
                .andExpect(jsonPath("$.inventory[0].quantity").value(1));

        // a sword is not a potion -> 409; selling something not owned -> 404
        mvc.perform(post("/api/heroes/" + id + "/potions/" + sword + "/use"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("NOT_A_POTION"));
        mvc.perform(post("/api/heroes/" + id + "/store/sell").contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(body, sword)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error").value("ITEM_NOT_IN_INVENTORY"));

        // sell the last potion for half the price (12): 10 + 12 = 22 coins, inventory empty
        mvc.perform(post("/api/heroes/" + id + "/store/sell").contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(body, potion)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coins").value(22))
                .andExpect(jsonPath("$.inventory", hasSize(0)));
    }

    @Test
    void badIdsAreValidated() throws Exception {
        long id = createHero("Checker");
        mvc.perform(post("/api/heroes/" + id + "/store/buy").contentType(MediaType.APPLICATION_JSON).content("{\"itemId\":9999}"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error").value("ITEM_NOT_FOUND"));
        mvc.perform(post("/api/heroes/999999/store/buy").contentType(MediaType.APPLICATION_JSON).content("{\"itemId\":1}"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error").value("HERO_NOT_FOUND"));
        mvc.perform(post("/api/heroes/" + id + "/store/buy").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        mvc.perform(get("/api/heroes/999999/inventory")).andExpect(status().isNotFound());
        mvc.perform(get("/api/quests").param("heroId", "999999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/quests")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/heroes/" + id + "/quests/9999/accept"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error").value("QUEST_NOT_FOUND"));
    }

    // ---- quests ------------------------------------------------------------------------

    @Test
    void theQuestListShowsTodaysDailyQuest() throws Exception {
        long id = createHero("Reader");
        String body = mvc.perform(get("/api/quests").param("heroId", String.valueOf(id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quests", hasSize(5)))
                .andExpect(jsonPath("$.dailyQuest", notNullValue()))
                .andExpect(jsonPath("$.quests[?(@.daily==true)]", hasSize(1)))
                .andExpect(jsonPath("$.quests[0].status").value("available"))
                .andReturn().getResponse().getContentAsString();

        // the daily quest is the pure function of today's date applied to the creator quests (ids ascending)
        List<Integer> creatorIds = JsonPath.read(body, "$.quests[?(@.type=='creator')].id");
        int expected = creatorIds.get(DailyQuestSelector.indexFor(LocalDate.now(ZoneOffset.UTC), creatorIds.size()));
        org.assertj.core.api.Assertions.assertThat((Integer) JsonPath.read(body, "$.dailyQuest.id")).isEqualTo(expected);

        // another hero sees the same daily quest
        long other = createHero("Reader Two");
        String body2 = mvc.perform(get("/api/quests").param("heroId", String.valueOf(other))).andReturn().getResponse().getContentAsString();
        org.assertj.core.api.Assertions.assertThat((Integer) JsonPath.read(body2, "$.dailyQuest.id")).isEqualTo(expected);
    }

    @Test
    void atMostThreeActiveQuestsAndNoQuestTwice() throws Exception {
        long id = createHero("Busy");
        int slime = questId(id, "Slime cleanup"), bones = questId(id, "Bone collector"),
                demon = questId(id, "Demon hunt"), dragon = questId(id, "Dragon trial");

        mvc.perform(post("/api/heroes/" + id + "/quests/" + slime + "/accept"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("active")).andExpect(jsonPath("$.progress").value(0));
        mvc.perform(post("/api/heroes/" + id + "/quests/" + slime + "/accept"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("QUEST_ALREADY_ACTIVE"));
        accept(id, bones);
        accept(id, demon);
        mvc.perform(post("/api/heroes/" + id + "/quests/" + dragon + "/accept"))          // the 4th
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("TOO_MANY_ACTIVE_QUESTS"));

        mvc.perform(get("/api/heroes/" + id + "/quests"))
                .andExpect(jsonPath("$.active", hasSize(3))).andExpect(jsonPath("$.completed", hasSize(0)));
    }

    @Test
    void aWonFightAdvancesQuestsAndPaysTheRewardOnce() throws Exception {
        long id = createHero("Slayer");
        int slime = questId(id, "Slime cleanup"), bones = questId(id, "Bone collector");
        accept(id, slime);
        accept(id, bones);

        // fight 1 (floor 1, a slime): "Slime cleanup" (1 slime) is completed and pays 30 coins + a Health Potion
        winOneFight(id);
        mvc.perform(get("/api/heroes/" + id + "/inventory"))
                .andExpect(jsonPath("$.coins").value(4 + 30))                 // 4 from the floor + 30 from the quest
                .andExpect(jsonPath("$.inventory[0].name").value("Health Potion"))
                .andExpect(jsonPath("$.inventory[0].quantity").value(1));
        mvc.perform(get("/api/heroes/" + id + "/quests"))
                .andExpect(jsonPath("$.completed", hasSize(1)))
                .andExpect(jsonPath("$.completed[0].title").value("Slime cleanup"))
                .andExpect(jsonPath("$.completed[0].status").value("done"))
                .andExpect(jsonPath("$.active", hasSize(1)));

        // fight 2 (floor 2, a skeleton): "Bone collector" gets 1 of 5; the finished slime quest is not paid again
        engine.enqueue(new EngineResponse(99, 0, 60, 0, "The hero wins."));
        mvc.perform(post("/api/heroes/" + id + "/battles").contentType(MediaType.APPLICATION_JSON).content("{\"power\":\"Slash\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questUpdates", hasSize(1)))
                .andExpect(jsonPath("$.questUpdates[0].title").value("Bone collector"))
                .andExpect(jsonPath("$.questUpdates[0].progress").value(1))
                .andExpect(jsonPath("$.questUpdates[0].target").value(5))
                .andExpect(jsonPath("$.questUpdates[0].completed").value(false))
                .andExpect(jsonPath("$.currentFloor").value(3));
        mvc.perform(get("/api/heroes/" + id + "/inventory"))
                .andExpect(jsonPath("$.coins").value(4 + 30 + 6))              // floor 2 pays 6
                .andExpect(jsonPath("$.inventory[0].quantity").value(1));
    }

    @Test
    void aRandomRewardQuestPaysFromTheRewardTable() throws Exception {
        long id = createHero("Gambler");
        accept(id, questId(id, "Mystery bounty"));

        engine.enqueue(new EngineResponse(99, 0, 60, 0, "The hero wins."));
        mvc.perform(post("/api/heroes/" + id + "/battles").contentType(MediaType.APPLICATION_JSON).content("{\"power\":\"Slash\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questUpdates[0].completed").value(true))
                .andExpect(jsonPath("$.questUpdates[0].reward").value("50 coins"));
        mvc.perform(get("/api/heroes/" + id + "/inventory")).andExpect(jsonPath("$.coins").value(4 + 50));
    }

    @Test
    void aFailedEngineCallLeavesQuestsAndCoinsUntouched() throws Exception {
        long id = createHero("Unlucky");
        accept(id, questId(id, "Slime cleanup"));
        engine.failWith(new com.aethra.engine.EngineException("engine down"));

        mvc.perform(post("/api/heroes/" + id + "/battles").contentType(MediaType.APPLICATION_JSON).content("{\"power\":\"Slash\"}"))
                .andExpect(status().isInternalServerError());

        mvc.perform(get("/api/heroes/" + id + "/quests")).andExpect(jsonPath("$.active[0].progress").value(0));
        mvc.perform(get("/api/heroes/" + id + "/inventory")).andExpect(jsonPath("$.coins").value(0));
    }
}
