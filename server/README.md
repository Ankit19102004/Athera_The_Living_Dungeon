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
       psql -d aethra -v ON_ERROR_STOP=1 -f database/migrations/004_boss_endings_leaderboard.sql   # boss, flags, runs

3. **Build the C++ engine** (needs CMake and a C++17 compiler):

       cd engine
       cmake -S . -B build && cmake --build build     # rebuild after pulling: the engine now accepts a power override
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

### Boss, endings, leaderboard (floor 100)

    # to try the boss without playing 99 floors, move a hero to floor 100 and give it some hp
    psql -d aethra -c "update players set current_floor=100, level=20, max_hp=400, hp=400 where id=1"

    # 1. fight one boss turn (same rules as a normal battle; the server picks the boss move)
    curl -s -X POST localhost:8080/api/heroes/1/boss/battles -H 'Content-Type: application/json' \
         -d '{"power":"Slash"}'

    # 2. read the leaderboard (default 10 rows, max 50)
    curl -s 'localhost:8080/api/leaderboard?limit=10'

    # 3. restart the run: finishes the old run if still open and returns the new hero's id
    curl -s -X POST localhost:8080/api/heroes/1/restart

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
| GET | `/api/heroes/{id}/boss` | boss phase, boss hp in percent, visible moves (409 `NOT_ON_BOSS_FLOOR` unless on floor 100) |
| POST | `/api/heroes/{id}/boss/battles` | one boss turn: `{"power":"Slash"}` -> status `ongoing`/`phase_changed`/`won`/`lost` (+ `ending` and `run` when over) |
| GET | `/api/heroes/{id}/ending` | the ending and run summary (409 `RUN_NOT_FINISHED` until the run is over) |
| GET | `/api/leaderboard?limit=10` | finished runs: rank, hero name, class, level, floor, ending, turns, time in seconds |
| GET | `/api/leaderboard/me?heroId=` | this hero's finished run and rank (404 `NO_FINISHED_RUN`) |
| POST | `/api/heroes/{id}/restart` | finish the run if open (ending `Abandoned`), create a new level-1 hero with the same name/class: `{"newHeroId":2}` |

Errors always look like `{"error":"CODE","message":"..."}`:
400 bad input; 402 `INSUFFICIENT_COINS`; 404 missing hero/floor/quest/item (`HERO_NOT_FOUND`,
`FLOOR_NOT_FOUND`, `QUEST_NOT_FOUND`, `ITEM_NOT_FOUND`, `ITEM_NOT_IN_INVENTORY`);
409 `TOO_MANY_ACTIVE_QUESTS`, `QUEST_ALREADY_ACTIVE`, `QUEST_ALREADY_DONE`, `NOT_A_POTION`,
`HERO_AT_FULL_HP`, `BATTLE_IN_PROGRESS`, `POWER_ON_COOLDOWN`, `NOT_ON_BOSS_FLOOR`, `RUN_FINISHED`,
`RUN_NOT_FINISHED`, `NOT_FOR_SALE`; 500 engine failure.

## Rules in short

- Loot chance on a won fight: 10% on floor 1 rising to 40% on floor 100, rolled from the hero's battle seed
  (same seed, same drop). Which item drops follows `items.drop_chance` (relative weights) and `min_floor`.
- Daily quest: a pure function of the UTC date (same quest for every hero that day).
- Random-reward quests pay a reward drawn from `quest_reward_table` once, when completed.
- Items carry an `is_creative` flag and a `custom_name` slot for names generated later.
- Weapon/shield/armor/elixir effects are stored but not applied in combat (the engine is unchanged).

## Boss, story flags, endings and leaderboard

- **Boss "Hollow King"** (floor 100): max hp 500 (`dungeon_floors`) and the power of every move (`enemy_moves`, rows with
  `enemy_type='boss'`) live in the database. The C++ engine rolls all damage; the server only chooses the move.
  Phase 1 (hp above 50%): Dragon Breath + Hollow Gaze (ignores the hero's guard). Phase 2 (hp 50% or less): Hollow Storm joins,
  with a 2-turn cooldown, and is used whenever it is ready. Phase 2 starts once; it is saved in `boss_state.phase` before the response.
- **Story flags** (`story_flags`, names in `story_flags_def`) are set only by the server, in the transaction of the turn:
  `spared_guard` (floor 25: every turn of the fight used a guard power for 2 turns while alive; the guard is not defeated and the
  hero moves on), `found_lantern` (the *Ember Lantern* dropped as loot; it is drop-only, not sold in the store),
  `wounded_hollow` (the boss left phase 1 while the hero had less than 25% hp).
- **Endings**: boss defeated + `found_lantern` -> *Ember Dawn*; else + `spared_guard` -> *Quiet Crown*; else *Hollow Victor*;
  hero hp 0 -> *Lost Crown*. The name is returned only when the fight is over. Restarting an unfinished run closes it as *Abandoned* (not a win).
- **Runs**: `runs` (one row per hero, `UNIQUE(hero_id)`) starts at the first battle (server clock), counts every turn and is finished once.
  Rank = win endings first, then floor reached, then shorter time, then higher level; equal runs share a rank.
