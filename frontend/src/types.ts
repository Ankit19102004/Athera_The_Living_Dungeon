// Response and request types. Each one mirrors a Java record in server/src/main/java/com/aethra/dto.
// Java `null` becomes `| null`; Java int / Integer / Long become number.

/** One of the hero's active powers (PowerView). */
export interface PowerView {
  slot: number; // 1..4
  name: string;
  type: "damage" | "heal" | "guard" | string;
  value: number;
  cooldown: number; // turns the power waits after use
  cooldownRemaining: number; // turns left before it can be used again
}

/** A hero with its 4 powers (HeroResponse). */
export interface Hero {
  id: number;
  name: string;
  gender: string;
  heroClass: string;
  level: number;
  xp: number;
  xpToNextLevel: number;
  hp: number;
  maxHp: number;
  coins: number;
  currentFloor: number;
  powersToLearn: number; // unspent level-ups
  activePowers: PowerView[];
  learnablePowers: string[]; // powers on offer while powersToLearn > 0
}

/** Current floor and the kind of enemy on it (FloorResponse). */
export interface Floor {
  floor: number;
  enemyType: string; // slime, skeleton, demon, dragon, boss
}

/** Body of POST /api/heroes (CreateHeroRequest). */
export interface CreateHeroRequest {
  name: string;
  gender: string;
  heroClass: string;
}

/** Body of POST /api/heroes/{id}/powers (LearnPowerRequest). */
export interface LearnPowerRequest {
  power: string;
  forgetSlot: number;
}

/** The item that dropped in a won fight (LootView). */
export interface LootView {
  itemId: number;
  name: string;
  type: string;
}

/** A quest whose progress changed in a fight (QuestUpdateView). */
export interface QuestUpdate {
  questId: number;
  title: string;
  progress: number;
  target: number;
  completed: boolean;
  reward: string | null;
}

/** Result of one battle turn (BattleResponse). */
export interface BattleResponse {
  summary: string; // what the hero did
  enemySummary: string | null; // what the enemy did in return
  heroHp: number;
  heroMaxHp: number;
  enemyHp: number;
  turn: number;
  status: "ONGOING" | "WON" | "LOST";
  won: boolean;
  lost: boolean;
  xpGained: number;
  coinsGained: number;
  levelsGained: number;
  currentFloor: number;
  powersToLearn: number;
  loot: LootView | null;
  questUpdates: QuestUpdate[];
}

/** A quest as the client sees it (QuestView). */
export interface Quest {
  id: number;
  title: string;
  giver: string | null;
  description: string | null;
  type: string; // creator, random_reward, generated
  targetEnemyType: string | null; // null = any enemy
  targetCount: number;
  coinReward: number;
  itemReward: string | null;
  randomReward: boolean;
  daily: boolean;
  status: "available" | "active" | "done";
  progress: number;
}

/** GET /api/quests?heroId= (QuestCatalogResponse). */
export interface QuestCatalog {
  date: string; // ISO date, e.g. 2026-12-09
  dailyQuest: Quest | null;
  quests: Quest[];
}

/** GET /api/heroes/{id}/quests (HeroQuestsResponse). */
export interface HeroQuests {
  active: Quest[];
  completed: Quest[];
}

/** A store item (ItemView). */
export interface StoreItem {
  id: number;
  name: string;
  type: string; // weapon, shield, armor, potion, elixir
  price: number;
  sellPrice: number;
  effectType: string;
  effectValue: number;
  creative: boolean;
  description: string | null;
}

/** One inventory line (InventoryEntryView). */
export interface InventoryEntry {
  itemId: number;
  name: string;
  type: string;
  quantity: number;
  equipped: boolean;
  effectType: string;
  effectValue: number;
  sellPrice: number;
  creative: boolean;
}

/** Coins plus items (InventoryResponse). */
export interface Inventory {
  coins: number;
  inventory: InventoryEntry[];
}

/** Result of using a potion (PotionUseResponse). */
export interface PotionUseResult {
  healed: number;
  hp: number;
  maxHp: number;
  coins: number;
  inventory: InventoryEntry[];
}

/** Error body of every failed request: {"error":"CODE","message":"..."} (ApiErrorResponse). */
export interface ApiErrorBody {
  error: string;
  message: string;
}

