// Screen 4: the guild. Lists the quests the hero can accept (the daily quest is marked), and the
// hero's active and completed quests with progress bars. Accept calls the server, which enforces
// the limit of 3 active quests (409).
import { useState } from "react";
import { acceptQuest, getHeroQuests, getQuestCatalog } from "../api";
import Bar from "../components/Bar";
import ErrorBox from "../components/ErrorBox";
import Loading from "../components/Loading";
import ScreenHeader from "../components/ScreenHeader";
import { titleCase } from "../format";
import { useHeroId } from "../hooks/useHeroId";
import { toApiError, useLoad } from "../hooks/useLoad";
import type { Quest } from "../types";

/** Reward line of a quest. */
function rewardText(q: Quest): string {
  if (q.randomReward) return "🎲 Random reward";
  const parts: string[] = [];
  if (q.coinReward > 0) parts.push(`🪙 ${q.coinReward} coins`);
  if (q.itemReward) parts.push(`🎁 ${q.itemReward}`);
  return parts.length ? parts.join(" + ") : "No reward";
}

/** "Defeat 5 slimes" / "Defeat 10 enemies" */
function goalText(q: Quest): string {
  const what = q.targetEnemyType ? titleCase(q.targetEnemyType).toLowerCase() : "enemy";
  const plural = q.targetEnemyType ? `${what}s` : "enemies";
  return `Defeat ${q.targetCount} ${q.targetCount === 1 ? what : plural}`;
}

interface CardProps {
  quest: Quest;
  action?: React.ReactNode;
  showProgress?: boolean;
}

/** One quest card. */
function QuestCard({ quest, action, showProgress = false }: CardProps) {
  return (
    <li className="panel quest-card">
      <div className="quest-head">
        <h3>{quest.title}</h3>
        {quest.daily && <span className="badge">Daily</span>}
      </div>
      {quest.giver && <p className="muted small-text">From {quest.giver}</p>}
      {quest.description && <p>{quest.description}</p>}
      <p>
        <strong>{goalText(quest)}</strong>
      </p>
      {showProgress && (
        <Bar
          value={quest.progress}
          max={quest.targetCount}
          label={`${quest.title} progress`}
          text={`${quest.progress} / ${quest.targetCount}`}
          kind="quest"
        />
      )}
      <p className="muted">{rewardText(quest)}</p>
      {action}
    </li>
  );
}

export default function Guild() {
  const heroId = useHeroId();
  const catalog = useLoad(() => getQuestCatalog(heroId), [heroId]);
  const mine = useLoad(() => getHeroQuests(heroId), [heroId]);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [message, setMessage] = useState<{ kind: "ok" | "error"; text: string } | null>(null);

  async function accept(q: Quest) {
    setBusyId(q.id);
    setMessage(null);
    try {
      await acceptQuest(heroId, q.id);
      setMessage({ kind: "ok", text: `Quest accepted: ${q.title}` });
      catalog.reload();
      mine.reload();
    } catch (e) {
      const err = toApiError(e);
      setMessage({
        kind: "error",
        text:
          err.code === "TOO_MANY_ACTIVE_QUESTS"
            ? "You already have 3 active quests. Finish one before accepting another."
            : err.message,
      });
    } finally {
      setBusyId(null);
    }
  }

  const available = (catalog.data?.quests ?? []).filter((q) => q.status === "available");
  const daily = catalog.data?.dailyQuest ?? null;

  return (
    <main className="screen">
      <ScreenHeader title="Guild" />
      {message && (
        <p className={message.kind === "ok" ? "notice notice-ok" : "notice notice-error"} role={message.kind === "ok" ? "status" : "alert"}>
          {message.text}
        </p>
      )}

      <h2>Available quests</h2>
      {catalog.loading && !catalog.data && <Loading text="Reading the quest board…" />}
      {catalog.error && <ErrorBox error={catalog.error} onRetry={catalog.reload} />}
      {catalog.data && (
        <>
          {daily && daily.status === "available" && <p className="muted">Today's daily quest: {daily.title}</p>}
          {available.length === 0 ? (
            <p className="panel">No new quests right now.</p>
          ) : (
            <ul className="card-list">
              {available.map((q) => (
                <QuestCard
                  key={q.id}
                  quest={q}
                  action={
                    <button type="button" className="btn small" disabled={busyId !== null} onClick={() => accept(q)}>
                      {busyId === q.id ? "Accepting…" : "Accept"}
                    </button>
                  }
                />
              ))}
            </ul>
          )}
        </>
      )}

      <h2>Active quests</h2>
      {mine.loading && !mine.data && <Loading />}
      {mine.error && <ErrorBox error={mine.error} onRetry={mine.reload} />}
      {mine.data &&
        (mine.data.active.length === 0 ? (
          <p className="panel">You have no active quests.</p>
        ) : (
          <ul className="card-list">
            {mine.data.active.map((q) => (
              <QuestCard key={q.id} quest={q} showProgress />
            ))}
          </ul>
        ))}

      <h2>Completed quests</h2>
      {mine.data &&
        (mine.data.completed.length === 0 ? (
          <p className="panel">Nothing completed yet.</p>
        ) : (
          <ul className="card-list">
            {mine.data.completed.map((q) => (
              <QuestCard key={q.id} quest={q} showProgress />
            ))}
          </ul>
        ))}
    </main>
  );
}
