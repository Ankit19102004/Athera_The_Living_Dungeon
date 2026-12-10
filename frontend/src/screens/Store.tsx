// Screen 5: the store. Lists every item with its price and effect; Buy calls the server, which
// answers 402 when the hero cannot pay. Selling is done in the Inventory screen.
import { useState } from "react";
import { buyItem, getInventory, getStoreItems } from "../api";
import ErrorBox from "../components/ErrorBox";
import Loading from "../components/Loading";
import ScreenHeader from "../components/ScreenHeader";
import { effectText, titleCase } from "../format";
import { useHeroId } from "../hooks/useHeroId";
import { toApiError, useLoad } from "../hooks/useLoad";
import type { StoreItem } from "../types";

export default function Store() {
  const heroId = useHeroId();
  const items = useLoad(getStoreItems, []);
  const wallet = useLoad(() => getInventory(heroId), [heroId]); // for the coins and owned counts
  const [busyId, setBusyId] = useState<number | null>(null);
  const [message, setMessage] = useState<{ kind: "ok" | "error"; text: string } | null>(null);

  async function buy(item: StoreItem) {
    setBusyId(item.id);
    setMessage(null);
    try {
      wallet.setData(await buyItem(heroId, item.id));
      setMessage({ kind: "ok", text: `Bought ${item.name}.` });
    } catch (e) {
      const err = toApiError(e);
      setMessage({ kind: "error", text: err.status === 402 ? "Not enough coins" : err.message });
    } finally {
      setBusyId(null);
    }
  }

  return (
    <main className="screen">
      <ScreenHeader title="Store" />
      {wallet.data && (
        <p className="coins-tag" aria-live="polite">
          🪙 {wallet.data.coins} coins
        </p>
      )}
      {wallet.error && <ErrorBox error={wallet.error} onRetry={wallet.reload} />}
      {message && (
        <p className={message.kind === "ok" ? "notice notice-ok" : "notice notice-error"} role={message.kind === "ok" ? "status" : "alert"}>
          {message.text}
        </p>
      )}

      {items.loading && !items.data && <Loading text="Opening the shop…" />}
      {items.error && <ErrorBox error={items.error} onRetry={items.reload} />}
      {items.data && (
        <ul className="card-list">
          {items.data.map((item) => {
            const owned = wallet.data?.inventory.find((i) => i.itemId === item.id)?.quantity ?? 0;
            return (
              <li key={item.id} className="panel item-card">
                <div className="item-head">
                  <h3>{item.name}</h3>
                  <span className="price">🪙 {item.price}</span>
                </div>
                <p className="muted small-text">
                  {titleCase(item.type)} · {effectText(item.effectType, item.effectValue)}
                  {owned > 0 ? ` · You own ${owned}` : ""}
                </p>
                {item.description && <p>{item.description}</p>}
                <button type="button" className="btn small" disabled={busyId !== null} onClick={() => buy(item)}>
                  {busyId === item.id ? "Buying…" : "Buy"}
                </button>
              </li>
            );
          })}
        </ul>
      )}
    </main>
  );
}
