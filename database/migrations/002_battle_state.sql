-- 002: server support (names up to 40 chars, per-hero cooldowns, unspent level-ups,
-- and the fight in progress). Run on a database created from the ORIGINAL schema.sql;
-- fresh installs already get all of this from schema.sql.
BEGIN;

ALTER TABLE players ALTER COLUMN name TYPE varchar(40);
ALTER TABLE players ADD COLUMN IF NOT EXISTS pending_power_picks integer NOT NULL DEFAULT 0
    CHECK (pending_power_picks >= 0);
ALTER TABLE player_powers ADD COLUMN IF NOT EXISTS cooldown_remaining integer NOT NULL DEFAULT 0
    CHECK (cooldown_remaining BETWEEN 0 AND 4);

CREATE TABLE IF NOT EXISTS battle_states (
    player_id          bigint  PRIMARY KEY REFERENCES players(id) ON DELETE CASCADE,
    floor_number       integer NOT NULL REFERENCES dungeon_floors(floor_number),
    enemy_hp           integer NOT NULL CHECK (enemy_hp >= 0),
    turn_count         integer NOT NULL DEFAULT 0 CHECK (turn_count >= 0),
    hero_guarding      boolean NOT NULL DEFAULT false,
    hero_guard_percent integer NOT NULL DEFAULT 50 CHECK (hero_guard_percent BETWEEN 0 AND 100),
    started_at         timestamptz NOT NULL DEFAULT now()
);

COMMIT;
