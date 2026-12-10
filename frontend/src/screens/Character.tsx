// Character board: a profile page for the hero in the style of a game character screen.
// Left: name, role, level badge and story. Middle: the hero sprite on the stage. Right: level
// and xp, stat tiles and the 4 active powers (the magnifier button opens a power's details).
// It only shows what GET /api/heroes/{id} returns; the role and story are display text.
import { useState } from "react";
import { Link } from "react-router-dom";
import { getHero } from "../api";
import { classInfo } from "../classInfo";
import Bar from "../components/Bar";
import ErrorBox from "../components/ErrorBox";
import Fighter from "../components/Fighter";
import LearnPower from "../components/LearnPower";
import Loading from "../components/Loading";
import { useHeroId } from "../hooks/useHeroId";
import { useReducedMotion } from "../hooks/useReducedMotion";
import { heroFighter } from "../sprites/bodies";
import { useLoad } from "../hooks/useLoad";
import type { PowerView } from "../types";

/** Symbol for a power type. */
function typeIcon(type: string): string {
  return type === "heal" ? "✚" : type === "guard" ? "🛡️" : "⚔️";
}

/** One sentence about a power, built from the numbers the server sends. */
function powerText(p: PowerView): string {
  const what =
    p.type === "heal"
      ? `Restores about ${p.value} HP.`
      : p.type === "guard"
        ? `Reduces the next hit by ${p.value}%.`
        : `Deals about ${p.value} damage.`;
  return `${what} Cooldown: ${p.cooldown} turn${p.cooldown === 1 ? "" : "s"}.`;
}

export default function Character() {
  const heroId = useHeroId();
  const { data: hero, loading, error, reload, setData } = useLoad(() => getHero(heroId), [heroId]);
  const [open, setOpen] = useState<number | null>(null); // slot whose details are shown
  const info = hero ? classInfo(hero.heroClass) : undefined;
  const motion = !useReducedMotion();

  return (
    <main className="screen screen-wide stage-page">
      {/* top bar: back, currencies */}
      <header className="topbar">
        <Link to="/" className="icon-btn" aria-label="Back to city">
          ←
        </Link>
        <h1 className="topbar-title">Character</h1>
        {hero && (
          <div className="pills">
            <span className="pill" title="Coins">
              🪙 {hero.coins}
            </span>
            <span className="pill" title="Current floor">
              🏰 {hero.currentFloor}
            </span>
          </div>
        )}
      </header>

      {loading && !hero && <Loading text="Calling your hero…" />}
      {error && <ErrorBox error={error} onRetry={reload} />}

      {hero && (
        <>
          <div className="board">
            {/* left: name card and story */}
            <section className="board-left">
              <div className="name-card">
                <h2>{hero.name}</h2>
                <p>
                  ⚔ {info?.role ?? hero.heroClass} · {hero.gender === "female" ? "Female" : "Male"}
                </p>
              </div>
              <div className="rank-row">
                <span className="rank-pill">
                  🏅 Floor {hero.currentFloor} / 100
                </span>
                <span className="rank-badge" title="Level">
                  {hero.level}
                </span>
              </div>
              <div className="lore">
                {(info?.lore ?? [info?.description ?? "A brave adventurer."]).map((paragraph, i) => (
                  <p key={i}>{paragraph}</p>
                ))}
              </div>
            </section>

            {/* middle: the hero on the stage */}
            <section className="board-figure" aria-label="Hero portrait">
              <div className="slot-circles" aria-label="Active power slots">
                {hero.activePowers.map((p) => (
                  <div key={p.slot} className={`slot-circle slot-${p.type}`} title={`${p.name} (${p.type})`}>
                    <span aria-hidden="true">{typeIcon(p.type)}</span>
                    <small>{p.slot}</small>
                  </div>
                ))}
              </div>
              <div className="board-sprite">
                <Fighter fighter={heroFighter(hero.heroClass)} action="idleLoop" scale={heroFighter(hero.heroClass).portraitScale} motion={motion} />
              </div>
              <div className="figure-shadow" aria-hidden="true" />
            </section>

            {/* right: level, stats, powers */}
            <section className="board-right">
              <div className="level-box">
                <p className="level-label">
                  <span className="level-chip">{hero.level}</span> Level
                </p>
                <Bar value={hero.xp} max={hero.xpToNextLevel} label="Experience" text={`XP ${hero.xp} / ${hero.xpToNextLevel}`} kind="xp" />
                <div className="stat-tiles">
                  <div className="stat-tile">
                    <span aria-hidden="true">❤️</span>
                    <span className="stat-name">Max HP</span>
                    <strong>{hero.maxHp}</strong>
                  </div>
                  <div className="stat-tile">
                    <span aria-hidden="true">💚</span>
                    <span className="stat-name">HP</span>
                    <strong>{hero.hp}</strong>
                  </div>
                  <div className="stat-tile">
                    <span aria-hidden="true">🪙</span>
                    <span className="stat-name">Coins</span>
                    <strong>{hero.coins}</strong>
                  </div>
                </div>

                <ul className="power-rows" aria-label="Active powers">
                  {hero.activePowers.map((p) => (
                    <li key={p.slot} className="power-row-wrap">
                      <div className="power-row">
                        <span className={`power-icon slot-${p.type}`} aria-hidden="true">
                          {typeIcon(p.type)}
                        </span>
                        <span className="power-row-name">{p.name}</span>
                        <button
                          type="button"
                          className="magnify"
                          aria-label={`Details of ${p.name}`}
                          aria-expanded={open === p.slot}
                          onClick={() => setOpen(open === p.slot ? null : p.slot)}
                        >
                          🔍
                        </button>
                      </div>
                      {open === p.slot && <p className="power-detail">{powerText(p)}</p>}
                    </li>
                  ))}
                </ul>
              </div>
            </section>
          </div>

          <LearnPower hero={hero} onLearned={setData} />

          {/* bottom buttons like the character screen: shortcuts and the big yellow button */}
          <div className="board-actions">
            <Link to="/inventory" className="btn-dark">
              🎒 Inventory
            </Link>
            <Link to="/guild" className="btn-dark">
              📜 Quests
            </Link>
            <Link to="/battle" className="btn-yellow">
              Enter the Dungeon
            </Link>
          </div>
        </>
      )}
    </main>
  );
}
