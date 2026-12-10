// Level-up panel. A hero has only 4 power slots, so the player first picks the new power,
// then the active power to forget. The server checks everything; this only sends the choice.
import { useState } from "react";
import { learnPower } from "../api";
import type { ApiError } from "../api";
import { toApiError } from "../hooks/useLoad";
import type { Hero } from "../types";
import ErrorBox from "./ErrorBox";

interface Props {
  hero: Hero;
  onLearned: (hero: Hero) => void; // called with the updated hero
}

export default function LearnPower({ hero, onLearned }: Props) {
  const [newPower, setNewPower] = useState<string>("");
  const [forgetSlot, setForgetSlot] = useState<number>(0);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);

  if (hero.powersToLearn <= 0 || hero.learnablePowers.length === 0) return null;

  async function submit() {
    setBusy(true);
    setError(null);
    try {
      const updated = await learnPower(hero.id, { power: newPower, forgetSlot });
      setNewPower("");
      setForgetSlot(0);
      onLearned(updated);
    } catch (e) {
      setError(toApiError(e));
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="panel panel-accent" aria-labelledby="learn-title">
      <h2 id="learn-title">Level up! Learn a new power</h2>
      <p>
        You have <strong>{hero.powersToLearn}</strong> new power{hero.powersToLearn > 1 ? "s" : ""} to learn, but only
        4 slots. Pick the new power, then the power to forget.
      </p>

      <fieldset className="choice-group">
        <legend>New power</legend>
        {hero.learnablePowers.map((name) => (
          <label key={name} className={`choice${newPower === name ? " is-selected" : ""}`}>
            <input type="radio" name="new-power" checked={newPower === name} onChange={() => setNewPower(name)} />
            {name}
          </label>
        ))}
      </fieldset>

      <fieldset className="choice-group">
        <legend>Forget</legend>
        {hero.activePowers.map((p) => (
          <label key={p.slot} className={`choice${forgetSlot === p.slot ? " is-selected" : ""}`}>
            <input type="radio" name="forget-slot" checked={forgetSlot === p.slot} onChange={() => setForgetSlot(p.slot)} />
            {p.name} <span className="muted">({p.type})</span>
          </label>
        ))}
      </fieldset>

      {error && <ErrorBox error={error} />}
      <button type="button" className="btn" disabled={busy || !newPower || forgetSlot === 0} onClick={submit}>
        {busy ? "Learning…" : "Learn power"}
      </button>
    </section>
  );
}
