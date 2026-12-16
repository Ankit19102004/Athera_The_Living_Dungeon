-- Test data for the H2 integration test (Hibernate creates the tables; this fills them).
-- Same numbers as database/seed.sql, trimmed to what the tests need.
INSERT INTO classes (id, name, base_hp, hp_per_level) VALUES
  (1, 'Warrior', 60, 10), (2, 'Mage', 40, 10), (3, 'Healer', 50, 10), (4, 'Rogue', 45, 10);

INSERT INTO powers (name, type, value, cooldown) VALUES
  ('Slash', 'damage', 7, 0), ('Guard', 'guard', 50, 1), ('Power Strike', 'damage', 12, 2),
  ('Whirlwind', 'damage', 9, 2), ('Shield Bash', 'damage', 8, 1), ('Iron Skin', 'guard', 75, 3),
  ('Berserk', 'damage', 18, 4), ('Earthquake', 'damage', 15, 3),
  ('Magic Missile', 'damage', 6, 0), ('Fireball', 'damage', 14, 2), ('Frost Lance', 'damage', 10, 1),
  ('Lightning Bolt', 'damage', 12, 2), ('Arcane Shield', 'guard', 50, 2), ('Mana Drain', 'heal', 8, 2),
  ('Meteor', 'damage', 22, 4), ('Chain Lightning', 'damage', 16, 3);

INSERT INTO class_powers (class_id, power_id)
  SELECT 1, id FROM powers WHERE name IN ('Slash','Guard','Power Strike','Whirlwind','Shield Bash','Iron Skin','Berserk','Earthquake');
INSERT INTO class_powers (class_id, power_id)
  SELECT 2, id FROM powers WHERE name IN ('Magic Missile','Fireball','Frost Lance','Lightning Bolt','Arcane Shield','Mana Drain','Meteor','Chain Lightning');

INSERT INTO dungeon_floors (floor_number, enemy_type, enemy_name, enemy_hp, enemy_power_name,
                            enemy_power_value, enemy_power_cooldown, xp_reward, coin_reward) VALUES
  (1,   'slime',    'Slime',    16, 'Splash',        3, 0,    8,    4),
  (2,   'skeleton', 'Skeleton', 23, 'Bone Slash',    5, 0,   11,    6),
  (25,  'dragon',   'Dragon',  280, 'Dragon Breath', 25, 0,   80,   52),
  (100, 'boss',     'Hollow King', 500, 'Dragon Breath', 12, 0, 1000, 1000);

-- ---- items (same names and prices as database/seed.sql; drop weight 0 = never dropped, so tests are deterministic) ----
INSERT INTO items (name, item_type, price, effect_type, effect_value, drop_chance, min_floor, is_creative, description) VALUES
  ('Rusty Sword',    'weapon',  50, 'attack_bonus',   2, 0, 1, false, 'A battered blade.'),
  ('Wooden Shield',  'shield',  40, 'defense_bonus',  1, 0, 1, false, 'Cheap but sturdy.'),
  ('Leather Armor',  'armor',   60, 'max_hp_bonus',  10, 0, 1, false, 'Light armor.'),
  ('Health Potion',  'potion',  25, 'heal_hp',       30, 0, 1, false, 'Restores 30 HP.'),
  ('Elixir of Life', 'elixir', 120, 'full_heal',      0, 0, 5, false, 'Fully restores HP.');

-- ---- quests: "Slime cleanup" needs only 1 slime here so one won fight completes it ----
INSERT INTO quests (title, giver, description, quest_type, target_enemy_type, target_count, coin_reward, item_reward_id) VALUES
  ('Slime cleanup',  'Old Marta',       'Defeat a slime.',       'creator',       'slime',    1,  30, (SELECT id FROM items WHERE name = 'Health Potion')),
  ('Bone collector', 'Captain Roe',     'Defeat 5 skeletons.',   'creator',       'skeleton', 5,  40, NULL),
  ('Demon hunt',     'Sister Elen',     'Defeat 3 demons.',      'creator',       'demon',    3, 150, NULL),
  ('Dragon trial',   'The Warden',      'Defeat 3 dragons.',     'creator',       'dragon',   3, 500, NULL),
  ('Mystery bounty', 'Hooded Stranger', 'Defeat any enemy.',     'random_reward', NULL,       1,   0, NULL);

-- only one possible random reward, so the result is predictable
INSERT INTO quest_reward_table (reward_type, coins, item_id, weight) VALUES ('coins', 50, NULL, 1);

-- ---- boss moves and story flags (same values as database/seed.sql) ----
INSERT INTO enemy_moves (enemy_type, name, power_type, power_value, cooldown, min_phase, ignores_guard, visible, weight) VALUES
  ('boss', 'Dragon Breath', 'damage', 12, 0, 1, false, true, 2),
  ('boss', 'Hollow Gaze',   'damage', 18, 0, 1, true,  true, 1),
  ('boss', 'Hollow Storm',  'damage', 26, 2, 2, false, true, 1);

INSERT INTO story_flags_def (name, description) VALUES
  ('spared_guard',   'Won the floor-25 fight with guard powers only.'),
  ('found_lantern',  'Picked up the Ember Lantern.'),
  ('wounded_hollow', 'Boss lost phase 1 while the hero was below 25% hp.');

INSERT INTO items (name, item_type, price, effect_type, effect_value, drop_chance, min_floor, is_creative, description)
VALUES ('Ember Lantern', 'armor', 0, 'max_hp_bonus', 5, 0, 40, false, 'A lantern whose flame never dies.');
