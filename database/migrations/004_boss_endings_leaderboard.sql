-- 004: Hollow King boss, story flags, endings and the leaderboard.
-- Run on a database created from the 003-era schema.sql + seed.sql. Safe to run twice.
BEGIN;

-- -----------------------------------------------------------------------------
-- Boss, story flags, endings and the leaderboard (migration 004 holds the same DDL).
-- -----------------------------------------------------------------------------

-- story_flags_def: the flags the server may set. story_flags.flag_key points here.
CREATE TABLE IF NOT EXISTS story_flags_def (
    name        varchar(64) PRIMARY KEY CHECK (length(name) > 0),
    description text        NOT NULL DEFAULT ''
);
-- defs first, so the foreign key below can never fail on a flag that is already stored
INSERT INTO story_flags_def (name, description) VALUES
    ('spared_guard', 'The hero won the floor-25 fight using only guard powers, without defeating the guard.'),
    ('found_lantern', 'The hero picked up the Ember Lantern from a loot drop.'),
    ('wounded_hollow', 'The Hollow King lost phase 1 while the hero had less than 25% hp.')
ON CONFLICT (name) DO NOTHING;
DO $$ BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'story_flags_flag_key_fkey') THEN
        ALTER TABLE story_flags ADD CONSTRAINT story_flags_flag_key_fkey
            FOREIGN KEY (flag_key) REFERENCES story_flags_def(name);
    END IF;
END $$;

-- enemy_moves: the moves of an enemy type. The server (not an AI) picks one each turn.
--   min_phase     first boss phase in which the move exists (1 or 2)
--   cooldown      enemy turns the move is unusable after it was used (0 = always ready)
--   ignores_guard the hero's guard does not reduce this move (it is "unguardable")
--   visible       listed by GET /boss
--   weight        relative chance among the ready moves without a cooldown
CREATE TABLE IF NOT EXISTS enemy_moves (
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
CREATE TABLE IF NOT EXISTS boss_state (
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
CREATE TABLE IF NOT EXISTS runs (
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
CREATE INDEX IF NOT EXISTS runs_leaderboard_idx ON runs (won DESC, floor_reached DESC, duration_seconds ASC, level DESC)
    WHERE finished_at IS NOT NULL;

-- spare-the-guard tracking inside the fight in progress (floor 25)
ALTER TABLE battle_states ADD COLUMN IF NOT EXISTS guard_only   boolean NOT NULL DEFAULT true;
ALTER TABLE battle_states ADD COLUMN IF NOT EXISTS guard_streak integer NOT NULL DEFAULT 0 CHECK (guard_streak >= 0);


-- ---- boss "Hollow King" (floor 100): max hp and move powers live HERE, not in code ----------
-- (The boss hp of the floor row is updated by the UPDATE below; boss_state copies it per hero.)
-- the old 5000-hp placeholder boss becomes the 500-hp Hollow King
UPDATE dungeon_floors
   SET enemy_name = 'Hollow King', enemy_hp = 500, enemy_power_name = 'Dragon Breath', enemy_power_value = 12
 WHERE floor_number = 100;

INSERT INTO enemy_moves (enemy_type, name, power_type, power_value, cooldown, min_phase, ignores_guard, visible, weight) VALUES
    ('boss', 'Dragon Breath', 'damage', 12, 0, 1, false, true, 2),   -- the normal dragon move
    ('boss', 'Hollow Gaze',   'damage', 18, 0, 1, true,  true, 1),   -- cannot be guarded against
    ('boss', 'Hollow Storm',  'damage', 26, 2, 2, false, true, 1)    -- phase 2 only, 2-turn cooldown
ON CONFLICT (enemy_type, name) DO NOTHING;

INSERT INTO story_flags_def (name, description) VALUES
    ('spared_guard',   'The hero won the floor-25 fight using only guard powers, without defeating the guard.'),
    ('found_lantern',  'The hero picked up the Ember Lantern from a loot drop.'),
    ('wounded_hollow', 'The Hollow King lost phase 1 while the hero had less than 25% hp.')
ON CONFLICT (name) DO NOTHING;

INSERT INTO items (name, item_type, price, effect_type, effect_value, drop_chance, min_floor, description)
VALUES ('Ember Lantern', 'armor', 0, 'max_hp_bonus', 5, 0.0600, 40, 'A lantern whose flame never dies. +5 max HP.')
ON CONFLICT (name) DO NOTHING;

COMMIT;
