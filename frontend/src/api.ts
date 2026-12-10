// The only file that talks to the server. One typed function per endpoint, all built on fetch.
import type {
  ApiErrorBody,
  BattleResponse,
  CreateHeroRequest,
  Floor,
  Hero,
  HeroQuests,
  Inventory,
  LearnPowerRequest,
  PotionUseResult,
  Quest,
  QuestCatalog,
  StoreItem,
} from "./types";

// Base URL from VITE_API_URL. Empty means "same origin", which the Vite dev proxy forwards to the backend.
const BASE_URL = (import.meta.env.VITE_API_URL ?? "").replace(/\/+$/, "");

/** An error from the server (status + code + message) or from the network (status 0). */
export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  constructor(status: number, code: string, message: string) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
  }
}

/** Sends one request and returns the parsed JSON, or throws an ApiError. */
async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  let response: Response;
  try {
    response = await fetch(`${BASE_URL}${path}`, {
      method,
      headers: body === undefined ? { Accept: "application/json" } : { "Content-Type": "application/json", Accept: "application/json" },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    throw new ApiError(0, "NETWORK_ERROR", "Cannot reach the server. Is it running?");
  }

  // Every answer should be JSON; a proxy error page is not, so parse defensively.
  let data: unknown = null;
  const text = await response.text();
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = null;
    }
  }

  if (!response.ok) {
    const err = data as Partial<ApiErrorBody> | null;
    throw new ApiError(
      response.status,
      err?.error ?? `HTTP_${response.status}`,
      err?.message ?? `The server answered with status ${response.status}.`,
    );
  }
  return data as T;
}

// ---- heroes -----------------------------------------------------------------

/** POST /api/heroes */
export const createHero = (req: CreateHeroRequest) => request<Hero>("POST", "/api/heroes", req);

/** GET /api/heroes/{id} */
export const getHero = (heroId: number) => request<Hero>("GET", `/api/heroes/${heroId}`);

/** GET /api/heroes/{id}/floor */
export const getFloor = (heroId: number) => request<Floor>("GET", `/api/heroes/${heroId}/floor`);

/** POST /api/heroes/{id}/powers: learn a power after a level-up, forgetting one slot. */
export const learnPower = (heroId: number, req: LearnPowerRequest) =>
  request<Hero>("POST", `/api/heroes/${heroId}/powers`, req);

// ---- battle -----------------------------------------------------------------

/** POST /api/heroes/{id}/battles: play one turn with the named power. */
export const fight = (heroId: number, power: string) =>
  request<BattleResponse>("POST", `/api/heroes/${heroId}/battles`, { power });

// ---- quests -----------------------------------------------------------------

/** GET /api/quests?heroId= */
export const getQuestCatalog = (heroId: number) => request<QuestCatalog>("GET", `/api/quests?heroId=${heroId}`);

/** POST /api/heroes/{id}/quests/{questId}/accept */
export const acceptQuest = (heroId: number, questId: number) =>
  request<Quest>("POST", `/api/heroes/${heroId}/quests/${questId}/accept`);

/** GET /api/heroes/{id}/quests */
export const getHeroQuests = (heroId: number) => request<HeroQuests>("GET", `/api/heroes/${heroId}/quests`);

// ---- store and inventory ----------------------------------------------------

/** GET /api/store/items */
export const getStoreItems = () => request<StoreItem[]>("GET", "/api/store/items");

/** POST /api/heroes/{id}/store/buy */
export const buyItem = (heroId: number, itemId: number) =>
  request<Inventory>("POST", `/api/heroes/${heroId}/store/buy`, { itemId });

/** POST /api/heroes/{id}/store/sell: pays half the price. */
export const sellItem = (heroId: number, itemId: number) =>
  request<Inventory>("POST", `/api/heroes/${heroId}/store/sell`, { itemId });

/** GET /api/heroes/{id}/inventory */
export const getInventory = (heroId: number) => request<Inventory>("GET", `/api/heroes/${heroId}/inventory`);

/** POST /api/heroes/{id}/potions/{itemId}/use */
export const usePotion = (heroId: number, itemId: number) =>
  request<PotionUseResult>("POST", `/api/heroes/${heroId}/potions/${itemId}/use`);
