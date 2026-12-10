// The current hero id lives in localStorage. Storage can be blocked (private mode, full disk),
// so every read and write is wrapped in try/catch; a memory copy keeps the session working anyway.

const KEY = "aethra.heroId";
let memoryId: number | null = null;

/** The saved hero id, or null when no hero is chosen. */
export function getHeroId(): number | null {
  try {
    const raw = window.localStorage.getItem(KEY);
    if (raw !== null) {
      const id = Number(raw);
      return Number.isInteger(id) && id > 0 ? id : null;
    }
    return null;
  } catch {
    return memoryId;
  }
}

/** Remember the hero id. */
export function setHeroId(id: number): void {
  memoryId = id;
  try {
    window.localStorage.setItem(KEY, String(id));
  } catch {
    /* storage unavailable: the memory copy is used */
  }
}

/** Forget the current hero (the hero stays in the database). */
export function clearHeroId(): void {
  memoryId = null;
  try {
    window.localStorage.removeItem(KEY);
  } catch {
    /* nothing to clear */
  }
}
