-- =============================================================================
-- Aethra: The Living Dungeon  --  PostgreSQL schema (PostgreSQL 12+)
--
-- Run:   psql -d aethra -v ON_ERROR_STOP=1 -f database/schema.sql
-- Re-running is safe: everything is dropped and recreated (DEV ONLY!).
-- =============================================================================

BEGIN;

DROP TABLE IF EXISTS battle_states   CASCADE;
DROP TABLE IF EXISTS quest_reward_table CASCADE;
DROP TABLE IF EXISTS story_flags     CASCADE;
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
