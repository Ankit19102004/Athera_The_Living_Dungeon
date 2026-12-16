-- =============================================================================
-- Aethra: The Living Dungeon  --  PostgreSQL schema (PostgreSQL 12+)
--
-- Run:   psql -d aethra -v ON_ERROR_STOP=1 -f database/schema.sql
-- Re-running is safe: everything is dropped and recreated (DEV ONLY!).
-- =============================================================================

BEGIN;

DROP TABLE IF EXISTS battle_states   CASCADE;
DROP TABLE IF EXISTS quest_reward_table CASCADE;
DROP TABLE IF EXISTS runs            CASCADE;
DROP TABLE IF EXISTS boss_state      CASCADE;
DROP TABLE IF EXISTS enemy_moves     CASCADE;
DROP TABLE IF EXISTS story_flags     CASCADE;
DROP TABLE IF EXISTS story_flags_def CASCADE;
DROP TABLE IF EXISTS player_quests   CASCADE;
DROP TABLE IF EXISTS quests          CASCADE;
DROP TABLE IF EXISTS inventory       CASCADE;
DROP TABLE IF EXISTS items           CASCADE;
DROP TABLE IF EXISTS player_powers   CASCADE;
DROP TABLE IF EXISTS class_powers    CASCADE;
DROP TABLE IF EXISTS powers          CASCADE;
DROP TABLE IF EXISTS players         CASCADE;
DROP TABLE IF EXISTS dungeon_floors  CASCADE;
DROP TABLE IF EXISTS classes         CASCADE;

-- -----------------------------------------------------------------------------
-- classes: the four hero classes and their starting / growth stats.
-- (Not in the original table list, but players and class_powers need something
--  to point at, and seed.sql must "insert all 4 classes".)
-- -----------------------------------------------------------------------------
CREATE TABLE classes (
    id           smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name         varchar(20) NOT NULL UNIQUE
                 CHECK (name IN ('Warrior', 'Mage', 'Healer', 'Rogue')),
    base_hp      integer NOT NULL CHECK (base_hp > 0),        -- max_hp at level 1
    hp_per_level integer NOT NULL DEFAULT 10 CHECK (hp_per_level >= 0)
);

-- -----------------------------------------------------------------------------
-- players: one row per hero.
-- -----------------------------------------------------------------------------
CREATE TABLE players (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name          varchar(40) NOT NULL CHECK (length(btrim(name)) > 0),
    gender        varchar(6)  NOT NULL CHECK (gender IN ('male', 'female')),
    class_id      smallint    NOT NULL REFERENCES classes(id),
    level         integer     NOT NULL DEFAULT 1 CHECK (level >= 1),
    xp            integer     NOT NULL DEFAULT 0 CHECK (xp >= 0),
    max_hp        integer     NOT NULL CHECK (max_hp > 0),
    hp            integer     NOT NULL CHECK (hp >= 0),
    coins         integer     NOT NULL DEFAULT 0 CHECK (coins >= 0),
    current_floor integer     NOT NULL DEFAULT 1
                  CHECK (current_floor BETWEEN 1 AND 100),
    -- level-ups not yet spent: each one lets the hero swap in a new power
    pending_power_picks integer NOT NULL DEFAULT 0 CHECK (pending_power_picks >= 0),
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    CHECK (hp <= max_hp),
    -- lets player_powers prove that a slot's power matches the hero's class
    UNIQUE (id, class_id)
);
CREATE INDEX players_class_idx ON players (class_id);

-- -----------------------------------------------------------------------------
-- powers: every power in the game. type + value + cooldown (in turns).
--   damage -> value = base damage
--   heal   -> value = base HP restored
--   guard  -> value = % of incoming damage blocked next hit (50 = halves it)
-- -----------------------------------------------------------------------------
CREATE TABLE powers (
    id       integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name     varchar(40) NOT NULL UNIQUE,
    type     varchar(6)  NOT NULL CHECK (type IN ('damage', 'heal', 'guard')),
    value    integer     NOT NULL CHECK (value >= 0),
    cooldown integer     NOT NULL DEFAULT 0 CHECK (cooldown BETWEEN 0 AND 4),
    CHECK (type <> 'guard' OR value BETWEEN 1 AND 100)
);

-- class_powers: the 8-power pool of each class.
CREATE TABLE class_powers (
    class_id smallint NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
    power_id integer  NOT NULL REFERENCES powers(id)  ON DELETE CASCADE,
    PRIMARY KEY (class_id, power_id),
    UNIQUE (power_id)                     -- a power belongs to exactly one class
);

-- -----------------------------------------------------------------------------
-- player_powers: the (up to) 4 active slots of a hero.
-- The two composite FKs guarantee the power really is in the hero's class pool.
-- Level-up "forget one to learn one" = UPDATE ... SET power_id = <new> WHERE slot = n.
-- -----------------------------------------------------------------------------
CREATE TABLE player_powers (
    player_id bigint   NOT NULL,
    class_id  smallint NOT NULL,
    slot      smallint NOT NULL CHECK (slot BETWEEN 1 AND 4),
    power_id  integer  NOT NULL,
    -- turns left before this power can be used again (0 = ready); reset after each fight
    cooldown_remaining integer NOT NULL DEFAULT 0 CHECK (cooldown_remaining BETWEEN 0 AND 4),
    PRIMARY KEY (player_id, slot),
    -- DEFERRABLE so two slots can be swapped inside one transaction
    UNIQUE (player_id, power_id) DEFERRABLE INITIALLY IMMEDIATE,
    FOREIGN KEY (player_id, class_id) REFERENCES players (id, class_id)
        ON DELETE CASCADE,
    FOREIGN KEY (class_id, power_id)  REFERENCES class_powers (class_id, power_id)
);

-- -----------------------------------------------------------------------------
-- dungeon_floors: one row per floor (1..100). The C++ engine uses the same
-- formulas (see engine/monster.h), so keep both in sync.
-- -----------------------------------------------------------------------------
CREATE TABLE dungeon_floors (
    floor_number         integer PRIMARY KEY CHECK (floor_number BETWEEN 1 AND 100),
    enemy_type           varchar(10) NOT NULL
                         CHECK (enemy_type IN ('slime', 'skeleton', 'demon', 'dragon', 'boss')),
    enemy_name           varchar(60) NOT NULL,
    enemy_hp             integer NOT NULL CHECK (enemy_hp > 0),
    enemy_power_name     varchar(40) NOT NULL,
    enemy_power_value    integer NOT NULL CHECK (enemy_power_value >= 0),
    enemy_power_cooldown integer NOT NULL DEFAULT 0 CHECK (enemy_power_cooldown BETWEEN 0 AND 4),
    xp_reward            integer NOT NULL CHECK (xp_reward >= 0),
    coin_reward          integer NOT NULL CHECK (coin_reward >= 0),
    -- enemy type must match the floor band; floor 100 (and only it) is the boss
    CHECK (   (floor_number BETWEEN  1 AND  10 AND enemy_type IN ('slime', 'skeleton'))
           OR (floor_number BETWEEN 11 AND  20 AND enemy_type = 'demon')
           OR (floor_number BETWEEN 21 AND  99 AND enemy_type = 'dragon')
           OR (floor_number = 100              AND enemy_type = 'boss'))
);

-- -----------------------------------------------------------------------------
-- items: weapons, shields, armor, potions, elixirs. Selling returns half the
-- price (integer division), exposed as a generated column.
-- -----------------------------------------------------------------------------
CREATE TABLE items (
    id           integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name         varchar(60) NOT NULL UNIQUE,
    item_type    varchar(10) NOT NULL
                 CHECK (item_type IN ('weapon', 'shield', 'armor', 'potion', 'elixir')),
    price        integer NOT NULL CHECK (price >= 0),
    sell_price   integer GENERATED ALWAYS AS (price / 2) STORED,
    effect_type  varchar(20) NOT NULL
                 CHECK (effect_type IN ('attack_bonus', 'defense_bonus', 'heal_hp',
                                        'full_heal', 'max_hp_bonus')),
    effect_value integer NOT NULL DEFAULT 0 CHECK (effect_value >= 0),
    drop_chance  numeric(5,4) NOT NULL DEFAULT 0.0500 CHECK (drop_chance BETWEEN 0 AND 1),
    min_floor    integer NOT NULL DEFAULT 1 CHECK (min_floor BETWEEN 1 AND 100),
    -- "creative" items get a generated name later (stored per hero in inventory.custom_name)
    is_creative  boolean NOT NULL DEFAULT false,
    description  text NOT NULL DEFAULT ''
);

-- inventory: what each hero owns.
CREATE TABLE inventory (
    player_id bigint  NOT NULL REFERENCES players(id) ON DELETE CASCADE,
    item_id   integer NOT NULL REFERENCES items(id),
    quantity  integer NOT NULL DEFAULT 1 CHECK (quantity > 0),
    equipped  boolean NOT NULL DEFAULT false,
    custom_name varchar(80),                          -- generated name of a "creative" item
    acquired_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (player_id, item_id)
);

-- -----------------------------------------------------------------------------
-- quests + player_quests
-- -----------------------------------------------------------------------------
CREATE TABLE quests (
    id             integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    title          varchar(120) NOT NULL UNIQUE,
    giver          varchar(60)  NOT NULL,            -- NPC who gives the quest
    description    text NOT NULL DEFAULT '',
    -- creator = written by hand; random_reward = reward drawn from quest_reward_table;
    -- generated = placeholder for quests invented later
    quest_type        varchar(13) NOT NULL DEFAULT 'creator'
                      CHECK (quest_type IN ('creator', 'random_reward', 'generated')),
    target_enemy_type varchar(10)                      -- NULL = any enemy counts
                      CHECK (target_enemy_type IN ('slime', 'skeleton', 'demon', 'dragon', 'boss')),
    target_count      integer NOT NULL DEFAULT 1 CHECK (target_count >= 1),
    coin_reward    integer NOT NULL DEFAULT 0 CHECK (coin_reward >= 0),
    item_reward_id integer REFERENCES items(id) ON DELETE SET NULL   -- optional
);

-- Reward table for random_reward quests: one row = one possible reward.
CREATE TABLE quest_reward_table (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    reward_type varchar(5) NOT NULL CHECK (reward_type IN ('coins', 'item')),
    coins       integer CHECK (coins > 0),
    item_id     integer REFERENCES items(id) ON DELETE CASCADE,
    weight      integer NOT NULL DEFAULT 1 CHECK (weight > 0),
    CHECK (   (reward_type = 'coins' AND coins IS NOT NULL AND item_id IS NULL)
           OR (reward_type = 'item'  AND item_id IS NOT NULL AND coins IS NULL))
);

CREATE TABLE player_quests (
    player_id    bigint  NOT NULL REFERENCES players(id) ON DELETE CASCADE,
    quest_id     integer NOT NULL REFERENCES quests(id)  ON DELETE CASCADE,
    status       varchar(6) NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'done')),
    progress     integer NOT NULL DEFAULT 0 CHECK (progress >= 0),   -- enemies defeated so far
    accepted_at  timestamptz NOT NULL DEFAULT now(),
    completed_at timestamptz,
    PRIMARY KEY (player_id, quest_id),
    CHECK ((status = 'done') = (completed_at IS NOT NULL))
);

-- -----------------------------------------------------------------------------
-- story_flags: key/value flags per hero, used later to decide the ending.
-- -----------------------------------------------------------------------------
CREATE TABLE story_flags (
    player_id  bigint NOT NULL REFERENCES players(id) ON DELETE CASCADE,
    flag_key   varchar(64) NOT NULL CHECK (length(flag_key) > 0),
    flag_value boolean NOT NULL DEFAULT true,
    set_at     timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (player_id, flag_key)
);

-- -----------------------------------------------------------------------------
-- battle_states: the fight in progress (at most one per hero). Rows are deleted
-- when the fight ends. Keeps the enemy's hp between turns.
-- -----------------------------------------------------------------------------
CREATE TABLE battle_states (
    player_id          bigint  PRIMARY KEY REFERENCES players(id) ON DELETE CASCADE,
    floor_number       integer NOT NULL REFERENCES dungeon_floors(floor_number),
    enemy_hp           integer NOT NULL CHECK (enemy_hp >= 0),
    turn_count         integer NOT NULL DEFAULT 0 CHECK (turn_count >= 0),
    hero_guarding      boolean NOT NULL DEFAULT false,
    hero_guard_percent integer NOT NULL DEFAULT 50 CHECK (hero_guard_percent BETWEEN 0 AND 100),
    started_at         timestamptz NOT NULL DEFAULT now()
);

-- Keep players.updated_at fresh.
CREATE OR REPLACE FUNCTION touch_updated_at() RETURNS trigger AS $$
BEGIN
    NEW.updated_at := now();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER players_touch BEFORE UPDATE ON players
    FOR EACH ROW EXECUTE FUNCTION touch_updated_at();

COMMIT;

-- -----------------------------------------------------------------------------
-- Boss, story flags, endings and the leaderboard (migration 004 holds the same DDL).
-- -----------------------------------------------------------------------------

-- story_flags_def: the flags the server may set. story_flags.flag_key points here.
CREATE TABLE story_flags_def (
    name        varchar(64) PRIMARY KEY CHECK (length(name) > 0),
    description text        NOT NULL DEFAULT ''
);
ALTER TABLE story_flags
    ADD CONSTRAINT story_flags_flag_key_fkey FOREIGN KEY (flag_key) REFERENCES story_flags_def(name);

-- enemy_moves: the moves of an enemy type. The server (not an AI) picks one each turn.
--   min_phase     first boss phase in which the move exists (1 or 2)
--   cooldown      enemy turns the move is unusable after it was used (0 = always ready)
--   ignores_guard the hero's guard does not reduce this move (it is "unguardable")
--   visible       listed by GET /boss
--   weight        relative chance among the ready moves without a cooldown
CREATE TABLE enemy_moves (
    id            integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    enemy_type    varchar(10) NOT NULL
                  CHECK (enemy_type IN ('slime', 'skeleton', 'demon', 'dragon', 'boss')),
    name          varchar(40) NOT NULL,
    power_type    varchar(6)  NOT NULL DEFAULT 'damage' CHECK (power_type IN ('damage', 'heal', 'guard')),
    power_value   integer     NOT NULL CHECK (power_value >= 0),
    cooldown      integer     NOT NULL DEFAULT 0 CHECK (cooldown BETWEEN 0 AND 4),
    min_phase     integer     NOT NULL DEFAULT 1 CHECK (min_phase BETWEEN 1 AND 2),
    ignores_guard boolean     NOT NULL DEFAULT false,
    visible       boolean     NOT NULL DEFAULT true,
    weight        integer     NOT NULL DEFAULT 1 CHECK (weight > 0),
    UNIQUE (enemy_type, name)
);

-- boss_state: the boss fight of one hero. `phase` changes 1 -> 2 once; phase_changed_at records when.
CREATE TABLE boss_state (
    hero_id          bigint PRIMARY KEY REFERENCES players(id) ON DELETE CASCADE,
    phase            integer     NOT NULL DEFAULT 1 CHECK (phase IN (1, 2)),
    boss_hp          integer     NOT NULL CHECK (boss_hp >= 0),
    boss_max_hp      integer     NOT NULL CHECK (boss_max_hp > 0),
    special_cooldown integer     NOT NULL DEFAULT 0 CHECK (special_cooldown >= 0),
    phase_changed_at timestamptz,
    CHECK ((phase = 1 AND phase_changed_at IS NULL) OR (phase = 2 AND phase_changed_at IS NOT NULL))
);

-- runs: one row per hero (UNIQUE hero_id). Created at the first battle; finished_at/ending are
-- filled once when the run ends. The leaderboard lists rows with finished_at NOT NULL only.
CREATE TABLE runs (
    id               bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    hero_id          bigint      NOT NULL UNIQUE REFERENCES players(id) ON DELETE CASCADE,
    hero_name        varchar(40) NOT NULL,
    hero_class       varchar(10) NOT NULL,
    level            integer     NOT NULL CHECK (level >= 1),
    floor_reached    integer     NOT NULL CHECK (floor_reached BETWEEN 1 AND 100),
    ending           varchar(20),
    won              boolean     NOT NULL DEFAULT false,
    total_turns      integer     NOT NULL DEFAULT 0 CHECK (total_turns >= 0),
    started_at       timestamptz NOT NULL,
    finished_at      timestamptz,
    duration_seconds bigint      CHECK (duration_seconds >= 0),
    CHECK ((finished_at IS NULL AND ending IS NULL AND duration_seconds IS NULL)
        OR (finished_at IS NOT NULL AND ending IS NOT NULL AND duration_seconds IS NOT NULL))
);
CREATE INDEX runs_leaderboard_idx ON runs (won DESC, floor_reached DESC, duration_seconds ASC, level DESC)
    WHERE finished_at IS NOT NULL;

-- spare-the-guard tracking inside the fight in progress (floor 25)
ALTER TABLE battle_states ADD COLUMN guard_only   boolean NOT NULL DEFAULT true;
ALTER TABLE battle_states ADD COLUMN guard_streak integer NOT NULL DEFAULT 0 CHECK (guard_streak >= 0);
