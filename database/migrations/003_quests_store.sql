-- 003: quests with progress, the store, loot and the random-reward table.
-- Run on a database created from the 002-era schema.sql; fresh installs already get all of
-- this from schema.sql + seed.sql. Safe to run twice.
BEGIN;

ALTER TABLE items     ADD COLUMN IF NOT EXISTS is_creative boolean NOT NULL DEFAULT false;
ALTER TABLE inventory ADD COLUMN IF NOT EXISTS custom_name varchar(80);
ALTER TABLE inventory ADD COLUMN IF NOT EXISTS acquired_at timestamptz NOT NULL DEFAULT now();

ALTER TABLE quests ADD COLUMN IF NOT EXISTS quest_type varchar(13) NOT NULL DEFAULT 'creator'
    CHECK (quest_type IN ('creator', 'random_reward', 'generated'));
ALTER TABLE quests ADD COLUMN IF NOT EXISTS target_enemy_type varchar(10)
    CHECK (target_enemy_type IN ('slime', 'skeleton', 'demon', 'dragon', 'boss'));
ALTER TABLE quests ADD COLUMN IF NOT EXISTS target_count integer NOT NULL DEFAULT 1
    CHECK (target_count >= 1);

ALTER TABLE player_quests ADD COLUMN IF NOT EXISTS progress integer NOT NULL DEFAULT 0
    CHECK (progress >= 0);

CREATE TABLE IF NOT EXISTS quest_reward_table (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    reward_type varchar(5) NOT NULL CHECK (reward_type IN ('coins', 'item')),
    coins       integer CHECK (coins > 0),
    item_id     integer REFERENCES items(id) ON DELETE CASCADE,
    weight      integer NOT NULL DEFAULT 1 CHECK (weight > 0),
    CHECK (   (reward_type = 'coins' AND coins IS NOT NULL AND item_id IS NULL)
           OR (reward_type = 'item'  AND item_id IS NOT NULL AND coins IS NULL))
);

-- The three placeholder quests of the first seed are replaced by the real ones below
-- (only if nobody has accepted them).
DELETE FROM quests q
 WHERE q.title IN ('Slime Trouble', 'Bones of the Fallen', 'A Demon at the Gate')
   AND NOT EXISTS (SELECT 1 FROM player_quests pq WHERE pq.quest_id = q.id);

-- ---- 15 store items: 4 weapons, 3 shields, 3 armors, 2 potions, 3 elixirs ----------
-- drop_chance is the item's relative WEIGHT when a fight drops loot (min_floor = first floor it can drop on).
INSERT INTO items (name, item_type, price, effect_type, effect_value, drop_chance, min_floor, description) VALUES
    ('Rusty Sword',         'weapon',   50, 'attack_bonus',   2, 0.0800,  1, 'A battered blade. +2 damage.'),
    ('Iron Sword',          'weapon',  150, 'attack_bonus',   4, 0.0500,  5, 'Solid iron. +4 damage.'),
    ('Steel Sword',         'weapon',  400, 'attack_bonus',   8, 0.0300, 15, 'Keen steel. +8 damage.'),
    ('Dragonbone Blade',    'weapon', 1200, 'attack_bonus',  15, 0.0100, 30, 'Carved from a dragon rib. +15 damage.'),
    ('Wooden Shield',       'shield',   40, 'defense_bonus',  1, 0.0800,  1, 'Cheap but sturdy. Blocks 1 damage per hit.'),
    ('Iron Shield',         'shield',  120, 'defense_bonus',  2, 0.0500,  5, 'Blocks 2 damage per hit.'),
    ('Tower Shield',        'shield',  350, 'defense_bonus',  5, 0.0300, 15, 'A wall of steel. Blocks 5 damage per hit.'),
    ('Leather Armor',       'armor',    60, 'max_hp_bonus',  10, 0.0600,  1, 'Light armor. +10 max HP.'),
    ('Chainmail',           'armor',   200, 'max_hp_bonus',  20, 0.0400,  5, 'Linked rings. +20 max HP.'),
    ('Plate Armor',         'armor',   600, 'max_hp_bonus',  45, 0.0200, 20, 'Full plate. +45 max HP.'),
    ('Health Potion',       'potion',   25, 'heal_hp',       30, 0.2000,  1, 'Restores 30 HP.'),
    ('Greater Health Potion','potion',  70, 'heal_hp',       80, 0.1200, 10, 'Restores 80 HP.'),
    ('Elixir of Life',      'elixir',  120, 'full_heal',      0, 0.0300,  5, 'Fully restores HP.'),
    ('Elixir of Vigor',     'elixir',  200, 'max_hp_bonus',  15, 0.0200, 10, 'Permanently raises max HP by 15.'),
    ('Phoenix Elixir',      'elixir',  500, 'full_heal',      0, 0.0100, 25, 'Fully restores HP. Tastes of ash.')
ON CONFLICT (name) DO NOTHING;

-- ---- quests: 10 creator quests + 2 random-reward quests ------------------------------
-- target_enemy_type NULL = any enemy counts. A random_reward quest has no fixed reward:
-- its reward is picked from quest_reward_table when it is completed.
INSERT INTO quests (title, giver, description, quest_type, target_enemy_type, target_count, coin_reward, item_reward_id) VALUES
    ('Slime cleanup',      'Old Marta',        'Slimes are clogging the first floors. Defeat 5 of them.',            'creator', 'slime',     5,   30, (SELECT id FROM items WHERE name = 'Health Potion')),
    ('Slime purge',        'Old Marta',        'The slimes keep coming back. Defeat 15.',                            'creator', 'slime',    15,   90, NULL),
    ('Bone collector',     'Captain Roe',      'Bring me bones: defeat 5 skeletons.',                                'creator', 'skeleton',  5,   40, (SELECT id FROM items WHERE name = 'Wooden Shield')),
    ('Skeleton crusher',   'Captain Roe',      'The old guard rises again. Defeat 15 skeletons.',                    'creator', 'skeleton', 15,  120, (SELECT id FROM items WHERE name = 'Iron Shield')),
    ('Demon hunt',         'Sister Elen',      'Demons haunt the middle floors. Defeat 3.',                          'creator', 'demon',     3,  150, (SELECT id FROM items WHERE name = 'Greater Health Potion')),
    ('Demon slayer',       'Sister Elen',      'Cleanse the demon halls. Defeat 10 demons.',                         'creator', 'demon',    10,  400, (SELECT id FROM items WHERE name = 'Chainmail')),
    ('Dragon trial',       'The Warden',       'Prove yourself against the dragons. Defeat 3.',                      'creator', 'dragon',    3,  500, (SELECT id FROM items WHERE name = 'Steel Sword')),
    ('Dragon slayer',      'The Warden',       'Only a true hero fells ten dragons.',                                'creator', 'dragon',   10, 1500, (SELECT id FROM items WHERE name = 'Dragonbone Blade')),
    ('Dungeon wanderer',   'Innkeeper Bree',   'Defeat 10 enemies of any kind.',                                     'creator', NULL,       10,   60, (SELECT id FROM items WHERE name = 'Health Potion')),
    ('Floor sweeper',      'Innkeeper Bree',   'Defeat 30 enemies of any kind.',                                     'creator', NULL,       30,  200, (SELECT id FROM items WHERE name = 'Elixir of Vigor')),
    ('Mystery bounty',     'Hooded Stranger',  'Defeat 8 enemies. The reward is a surprise.',                        'random_reward', NULL,  8,    0, NULL),
    ('Treasure hunt',      'Hooded Stranger',  'Defeat 20 enemies. Fortune decides your reward.',                    'random_reward', NULL, 20,    0, NULL)
ON CONFLICT (title) DO NOTHING;

-- ---- reward table for random_reward quests (weight = relative chance) --------------
INSERT INTO quest_reward_table (reward_type, coins, item_id, weight)
SELECT v.reward_type, v.coins, (SELECT id FROM items WHERE name = v.item_name), v.weight
FROM (VALUES
    ('coins', 25,   NULL::varchar,              4),
    ('coins', 50,   NULL::varchar,              3),
    ('coins', 100,  NULL::varchar,              2),
    ('coins', 250,  NULL::varchar,              1),
    ('item',  NULL::int, 'Health Potion'::varchar,         3),
    ('item',  NULL::int, 'Greater Health Potion'::varchar, 2),
    ('item',  NULL::int, 'Iron Sword'::varchar,            1),
    ('item',  NULL::int, 'Elixir of Life'::varchar,        1)
) AS v(reward_type, coins, item_name, weight)
WHERE NOT EXISTS (SELECT 1 FROM quest_reward_table);

COMMIT;
