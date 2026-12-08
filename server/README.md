# Aethra server (Spring Boot 3, Java 21)

Stores the game state in PostgreSQL and calls the C++ combat engine as an external process.

## How to run

1. **Start PostgreSQL** and create the database:

       createdb aethra

2. **Run the schema and seed scripts** (from the project root; use `database/` if you moved them):

       psql -d aethra -v ON_ERROR_STOP=1 -f database/schema.sql
       psql -d aethra -v ON_ERROR_STOP=1 -f database/seed.sql

   Already have a database from an older version? Do not re-create it, run the migrations in order
   (both can be run twice safely):

       psql -d aethra -v ON_ERROR_STOP=1 -f database/migrations/002_battle_state.sql
       psql -d aethra -v ON_ERROR_STOP=1 -f database/migrations/003_quests_store.sql   # quests, loot, store

3. **Build the C++ engine** (needs CMake and a C++17 compiler):

       cd engine
       cmake -S . -B build && cmake --build build
       cd ..

4. **Set the settings** (environment variables, or edit `server/src/main/resources/application.yml`):

       export DB_URL=jdbc:postgresql://localhost:5432/aethra
       export DB_USER=postgres
       export DB_PASSWORD=postgres
       export ENGINE_PATH=$PWD/engine/build/aethra     # engine.path
       export ENGINE_TIMEOUT_MS=2000                   # engine.timeout-ms (default 2000)

5. **Start the server:**

       cd server
       ./mvnw spring-boot:run      # or: mvn spring-boot:run

   The API listens on http://localhost:8080.

## Run the tests

    ./mvnw test

(No PostgreSQL or compiled engine needed: the tests use H2 and a fake engine.)

## Example calls

    # create a hero, then fight one turn (a won fight pays xp + coins, rolls loot, advances quests)
    curl -s -X POST localhost:8080/api/heroes -H 'Content-Type: application/json' \
         -d '{"name":"Aria","gender":"female","heroClass":"Warrior"}'
    curl -s -X POST localhost:8080/api/heroes/1/battles -H 'Content-Type: application/json' \
         -d '{"power":"Slash"}'

    # 1. accept a quest (quest 1 = "Slime cleanup"; a 4th active quest gives 409)
    curl -s -X POST localhost:8080/api/heroes/1/quests/1/accept

    # 2. buy an item (item 1 = Rusty Sword; 402 if the hero has too few coins)
    curl -s -X POST localhost:8080/api/heroes/1/store/buy -H 'Content-Type: application/json' \
         -d '{"itemId":1}'

    # 3. use a potion (item 11 = Health Potion; 409 if not a potion or hp already full)
    curl -s -X POST localhost:8080/api/heroes/1/potions/11/use

## Endpoints

| Method | URL | What it does |
|---|---|---|
| POST | `/api/heroes` | create a hero (201) |
| GET | `/api/heroes/{id}` | hero with level, hp, coins, floor, 4 active powers |
| GET | `/api/heroes/{id}/floor` | current floor + enemy type |
| POST | `/api/heroes/{id}/battles` | play one turn: `{"power":"Slash"}`; the win turn also returns `loot` and `questUpdates` |
| POST | `/api/heroes/{id}/powers` | after a level-up: `{"power":"Meteor","forgetSlot":2}` |
| GET | `/api/quests?heroId=` | all quests, today's daily quest, and the hero's status/progress per quest |
| POST | `/api/heroes/{id}/quests/{questId}/accept` | accept a quest (max 3 active) |
| GET | `/api/heroes/{id}/quests` | the hero's active and completed quests |
| GET | `/api/store/items` | the store catalogue (with sell prices) |
| POST | `/api/heroes/{id}/store/buy` | `{"itemId":1}`: pay the price |
| POST | `/api/heroes/{id}/store/sell` | `{"itemId":1}`: get half the price back |
| POST | `/api/heroes/{id}/potions/{itemId}/use` | heal up to max hp, uses one potion |
| GET | `/api/heroes/{id}/inventory` | coins + items |

Errors always look like `{"error":"CODE","message":"..."}`:
400 bad input; 402 `INSUFFICIENT_COINS`; 404 missing hero/floor/quest/item (`HERO_NOT_FOUND`,
`FLOOR_NOT_FOUND`, `QUEST_NOT_FOUND`, `ITEM_NOT_FOUND`, `ITEM_NOT_IN_INVENTORY`);
409 `TOO_MANY_ACTIVE_QUESTS`, `QUEST_ALREADY_ACTIVE`, `QUEST_ALREADY_DONE`, `NOT_A_POTION`,
`HERO_AT_FULL_HP`, `BATTLE_IN_PROGRESS`, `POWER_ON_COOLDOWN`; 500 engine failure.

## Rules in short

- Loot chance on a won fight: 10% on floor 1 rising to 40% on floor 100, rolled from the hero's battle seed
  (same seed, same drop). Which item drops follows `items.drop_chance` (relative weights) and `min_floor`.
- Daily quest: a pure function of the UTC date (same quest for every hero that day).
- Random-reward quests pay a reward drawn from `quest_reward_table` once, when completed.
- Items carry an `is_creative` flag and a `custom_name` slot for names generated later.
- Weapon/shield/armor/elixir effects are stored but not applied in combat (the engine is unchanged).
