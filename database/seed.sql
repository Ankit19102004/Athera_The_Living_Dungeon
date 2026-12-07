-- =============================================================================
-- Aethra: The Living Dungeon  --  seed data
-- Run AFTER schema.sql:   psql -d aethra -v ON_ERROR_STOP=1 -f db/seed.sql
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
--  boss     hp 5000    power Dungeon Wrath 60  (special enemy, fight not implemented yet)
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
              ELSE 5000 END,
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

-- ---- 5 starter items (one of each type) ------------------------------------
INSERT INTO items (name, item_type, price, effect_type, effect_value, drop_chance, min_floor, description) VALUES
    ('Rusty Sword',     'weapon',  50, 'attack_bonus',  2, 0.0800, 1, 'A battered blade. +2 damage.'),
    ('Wooden Shield',   'shield',  40, 'defense_bonus', 1, 0.0800, 1, 'Cheap but sturdy. Blocks 1 damage per hit.'),
    ('Leather Armor',   'armor',   60, 'max_hp_bonus', 10, 0.0600, 1, 'Light armor. +10 max HP.'),
    ('Health Potion',   'potion',  25, 'heal_hp',      30, 0.2000, 1, 'Restores 30 HP.'),
    ('Elixir of Life',  'elixir', 120, 'full_heal',     0, 0.0300, 5, 'Fully restores HP.');

-- ---- a few starter quests --------------------------------------------------
INSERT INTO quests (title, giver, description, coin_reward, item_reward_id) VALUES
    ('Slime Trouble',   'Old Marta',   'Clear the slimes from the first floors.', 30,
        (SELECT id FROM items WHERE name = 'Health Potion')),
    ('Bones of the Fallen', 'Captain Roe', 'Defeat the skeletons that guard the tenth floor.', 80,
        (SELECT id FROM items WHERE name = 'Wooden Shield')),
    ('A Demon at the Gate', 'Sister Elen', 'Survive the demon halls (floors 11-20).', 200, NULL);

COMMIT;