-- =============================================================================
-- Aethra: The Living Dungeon  --  seed data
-- Run AFTER schema.sql:   psql -d aethra -v ON_ERROR_STOP=1 -f database/seed.sql
-- Numbers here MUST match engine/power.h (powers) and engine/monster.h (floors).
-- =============================================================================

BEGIN;

-- ---- classes ---------------------------------------------------------------
INSERT INTO classes (name, base_hp, hp_per_level) VALUES
    ('Warrior', 60, 10),
    ('Mage',    40, 10),
    ('Healer',  50, 10),
    ('Rogue',   45, 10);

-- ---- powers (32 = 4 classes x 8) -------------------------------------------
-- guard value = % of the next incoming hit that is blocked (50 = halves it).
INSERT INTO powers (name, type, value, cooldown) VALUES
    -- Warrior
    ('Slash',          'damage',  7, 0),
    ('Guard',          'guard',  50, 1),
    ('Power Strike',   'damage', 12, 2),
    ('Whirlwind',      'damage',  9, 2),
    ('Shield Bash',    'damage',  8, 1),
    ('Iron Skin',      'guard',  75, 3),
    ('Berserk',        'damage', 18, 4),
    ('Earthquake',     'damage', 15, 3),
    -- Mage
    ('Magic Missile',  'damage',  6, 0),
    ('Fireball',       'damage', 14, 2),
    ('Frost Lance',    'damage', 10, 1),
    ('Lightning Bolt', 'damage', 12, 2),
    ('Arcane Shield',  'guard',  50, 2),
    ('Mana Drain',     'heal',    8, 2),
    ('Meteor',         'damage', 22, 4),
    ('Chain Lightning','damage', 16, 3),
    -- Healer
    ('Smite',          'damage',  5, 0),
    ('Heal',           'heal',   12, 1),
    ('Holy Light',     'damage',  9, 1),
    ('Divine Shield',  'guard',  50, 2),
    ('Renew',          'heal',    8, 0),
    ('Greater Heal',   'heal',   25, 3),
    ('Radiance',       'damage', 12, 2),
    ('Sanctuary',      'guard',  75, 4),
    -- Rogue
    ('Stab',           'damage',  6, 0),
    ('Backstab',       'damage', 13, 2),
    ('Poison Dart',    'damage',  8, 1),
    ('Evade',          'guard',  75, 3),
    ('Smoke Bomb',     'guard',  50, 2),
    ('Bandage',        'heal',   10, 2),
    ('Fan of Knives',  'damage', 11, 2),
    ('Assassinate',    'damage', 20, 4);

-- ---- class_powers: which pool each power belongs to ------------------------
INSERT INTO class_powers (class_id, power_id)
SELECT c.id, p.id
FROM (VALUES
    ('Warrior','Slash'), ('Warrior','Guard'), ('Warrior','Power Strike'), ('Warrior','Whirlwind'),
    ('Warrior','Shield Bash'), ('Warrior','Iron Skin'), ('Warrior','Berserk'), ('Warrior','Earthquake'),
    ('Mage','Magic Missile'), ('Mage','Fireball'), ('Mage','Frost Lance'), ('Mage','Lightning Bolt'),
    ('Mage','Arcane Shield'), ('Mage','Mana Drain'), ('Mage','Meteor'), ('Mage','Chain Lightning'),
    ('Healer','Smite'), ('Healer','Heal'), ('Healer','Holy Light'), ('Healer','Divine Shield'),
    ('Healer','Renew'), ('Healer','Greater Heal'), ('Healer','Radiance'), ('Healer','Sanctuary'),
    ('Rogue','Stab'), ('Rogue','Backstab'), ('Rogue','Poison Dart'), ('Rogue','Evade'),
    ('Rogue','Smoke Bomb'), ('Rogue','Bandage'), ('Rogue','Fan of Knives'), ('Rogue','Assassinate')
) AS m(class_name, power_name)
JOIN classes c ON c.name = m.class_name
JOIN powers  p ON p.name = m.power_name;

-- ---- dungeon_floors: 100 floors --------------------------------------------
--  floors  1-10 : slime (odd floors) / skeleton (even floors)
--  floors 11-20 : demon        floors 21-99 : dragon        floor 100 : boss
--  slime    hp 12+4f   power Splash        3+f/2        (integer division)
--  skeleton hp 15+4f   power Bone Slash    4+f/2
--  demon    hp 40+6f   power Hellfire      8+f/2
--  dragon   hp 80+8f   power Dragon Breath 10+3f/5
--  boss     hp 500 "Hollow King" (see enemy_moves below; floor row updated after the insert)
--  rewards  xp 5+3f, coins 2+2f  (boss: 1000 / 1000)
INSERT INTO dungeon_floors
    (floor_number, enemy_type, enemy_name, enemy_hp, enemy_power_name,
     enemy_power_value, enemy_power_cooldown, xp_reward, coin_reward)
SELECT f, t,
       CASE t WHEN 'slime' THEN 'Slime' WHEN 'skeleton' THEN 'Skeleton'
              WHEN 'demon' THEN 'Demon' WHEN 'dragon' THEN 'Dragon'
              ELSE 'Aethra, the Living Dungeon' END,
       CASE t WHEN 'slime' THEN 12 + 4*f WHEN 'skeleton' THEN 15 + 4*f
              WHEN 'demon' THEN 40 + 6*f WHEN 'dragon' THEN 80 + 8*f
              ELSE 500 END,
       CASE t WHEN 'slime' THEN 'Splash' WHEN 'skeleton' THEN 'Bone Slash'
              WHEN 'demon' THEN 'Hellfire' WHEN 'dragon' THEN 'Dragon Breath'
              ELSE 'Dungeon Wrath' END,
       CASE t WHEN 'slime' THEN 3 + f/2 WHEN 'skeleton' THEN 4 + f/2
              WHEN 'demon' THEN 8 + f/2 WHEN 'dragon' THEN 10 + (3*f)/5
              ELSE 60 END,
       0,
       CASE t WHEN 'boss' THEN 1000 ELSE 5 + 3*f END,
       CASE t WHEN 'boss' THEN 1000 ELSE 2 + 2*f END
FROM (
    SELECT f,
           CASE WHEN f <= 10 AND f % 2 = 1 THEN 'slime'
                WHEN f <= 10                THEN 'skeleton'
                WHEN f <= 20                THEN 'demon'
                WHEN f <= 99                THEN 'dragon'
                ELSE 'boss' END AS t
    FROM generate_series(1, 100) AS f
) AS s;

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

-- ---- boss "Hollow King" (floor 100): max hp and move powers live HERE, not in code ----------
-- (The boss hp of the floor row is updated by the UPDATE below; boss_state copies it per hero.)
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
