// Screen 6: the inventory. Shows coins, hp and the items with quantities. Sell returns half the
// price (the server sends the amount as sellPrice); Use heals with a potion and is disabled
// when the hero is already at full hp.
import { useState } from "react";
import { getHero, getInventory, sellItem, usePotion } from "../api";
import Bar from "../components/Bar";
import ErrorBox from "../components/ErrorBox";
import Loading from "../components/Loading";
import ScreenHeader from "../components/ScreenHeader";
import { effectText, titleCase } from "../format";
import { useHeroId } from "../hooks/useHeroId";
import { toApiError, useLoad } from "../hooks/useLoad";
import type { InventoryEntry } from "../types";

export default function Inventory() {
  const heroId = useHeroId();
  const inv = useLoad(() => getInventory(heroId), [heroId]);
  const hero = useLoad(() => getHero(heroId), [heroId]);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [message, setMessage] = useState<{ kind: "ok" | "error"; text: string } | null>(null);

  async function sell(entry: InventoryEntry) {
    setBusyId(entry.itemId);
    setMessage(null);
    try {
      inv.setData(await sellItem(heroId, entry.itemId));
      setMessage({ kind: "ok", text: `Sold ${entry.name} for ${entry.sellPrice} coins.` });
    } catch (e) {
      setMessage({ kind: "error", text: toApiError(e).message });
    } finally {
      setBusyId(null);
    }
  }

  async function use(entry: InventoryEntry) {
    setBusyId(entry.itemId);
    setMessage(null);
    try {
      const res = await usePotion(heroId, entry.itemId);
      inv.setData({ coins: res.coins, inventory: res.inventory });
      if (hero.data) hero.setData({ ...hero.data, hp: res.hp, maxHp: res.maxHp });
      setMessage({ kind: "ok", text: `${entry.name} restored ${res.healed} HP.` });
    } catch (e) {
      setMessage({ kind: "error", text: toApiError(e).message });
    } finally {
      setBusyId(null);
    }
  }

  const fullHp = hero.data ? hero.data.hp >= hero.data.maxHp : false;

  return (
    <main className="screen">
      <ScreenHeader title="Inventory" />
      {hero.data && (
        <section className="panel">
          <Bar
            value={hero.data.hp}
            max={hero.data.maxHp}
            label="Hero HP"
            text={`HP ${hero.data.hp} / ${hero.data.maxHp}`}
            kind="hp"
          />
        </section>
      )}
      {hero.error && <ErrorBox error={hero.error} onRetry={hero.reload} />}
      {inv.data && (
        <p className="coins-tag" aria-live="polite">
          🪙 {inv.data.coins} coins
        </p>
      )}
      {message && (
        <p className={message.kind === "ok" ? "notice notice-ok" : "notice notice-error"} role={message.kind === "ok" ? "status" : "alert"}>
          {message.text}
        </p>
      )}

      {inv.loading && !inv.data && <Loading text="Opening your bag…" />}
      {inv.error && <ErrorBox error={inv.error} onRetry={inv.reload} />}
      {inv.data &&
        (inv.data.inventory.length === 0 ? (
          <p className="panel">Your bag is empty. Win fights for loot, or visit the store.</p>
        ) : (
          <ul className="card-list">
            {inv.data.inventory.map((entry) => (
              <li key={entry.itemId} className="panel item-card">
                <div className="item-head">
                  <h3>{entry.name}</h3>
                  <span className="qty">×{entry.quantity}</span>
                </div>
                <p className="muted small-text">
                  {titleCase(entry.type)} · {effectText(entry.effectType, entry.effectValue)}
                </p>
                <div className="row">
                  {entry.type === "potion" && (
                    <button
                      type="button"
                      className="btn small"
                      disabled={busyId !== null || fullHp || !hero.data}
                      onClick={() => use(entry)}
                    >
                      {busyId === entry.itemId ? "Working…" : fullHp ? "HP is full" : "Use"}
                    </button>
                  )}
                  <button type="button" className="btn small ghost" disabled={busyId !== null} onClick={() => sell(entry)}>
                    Sell for 🪙 {entry.sellPrice}
                  </button>
                </div>
              </li>
            ))}
          </ul>
        ))}
    </main>
  );
}
