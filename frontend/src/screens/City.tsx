// Screen 2: the city. Shows the hero (name, level, hp bar, coins, floor) and the buttons to the
// other screens. Also hosts the Restart button (forget the current hero id; the hero stays in the DB)
// and the level-up panel when the hero has a power to learn.
import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { getHero } from "../api";
import Bar from "../components/Bar";
import ErrorBox from "../components/ErrorBox";
import LearnPower from "../components/LearnPower";
import Loading from "../components/Loading";
import Portrait from "../components/Portrait";
import { GAME_NAME } from "../config";
import { heroFighter } from "../sprites/bodies";
import { useHeroId } from "../hooks/useHeroId";
import { useLoad } from "../hooks/useLoad";
import { clearHeroId } from "../storage";

export default function City() {
  const heroId = useHeroId();
  const navigate = useNavigate();
  const { data: hero, loading, error, reload, setData } = useLoad(() => getHero(heroId), [heroId]);
  const [confirmRestart, setConfirmRestart] = useState(false);

  function restart() {
    clearHeroId(); // only the browser forgets the hero
    navigate("/create");
  }

  return (
    <main className="screen">
      <h1 className="title">{GAME_NAME}</h1>
      {loading && !hero && <Loading text="Opening the city gates…" />}
      {error && <ErrorBox error={error} onRetry={reload} />}

      {hero && (
        <>
          <section className="panel hero-card" aria-label="Your hero">
            <div className="hero-card-head">
              <Portrait fighter={heroFighter(hero.heroClass)} size={72} />
              <div>
                <h2>{hero.name}</h2>
                <p className="muted">
                  Level {hero.level} {hero.heroClass}
                </p>
              </div>
            </div>
            <Bar value={hero.hp} max={hero.maxHp} label="Hero HP" text={`HP ${hero.hp} / ${hero.maxHp}`} kind="hp" />
            <Bar value={hero.xp} max={hero.xpToNextLevel} label="Experience" text={`XP ${hero.xp} / ${hero.xpToNextLevel}`} kind="xp" />
            <dl className="stats">
              <div>
                <dt>Coins</dt>
                <dd>🪙 {hero.coins}</dd>
              </div>
              <div>
                <dt>Floor</dt>
                <dd>{hero.currentFloor} / 100</dd>
              </div>
            </dl>
            <p className="muted small-text">Powers: {hero.activePowers.map((p) => p.name).join(", ")}</p>
          </section>

          <LearnPower hero={hero} onLearned={setData} />

          <nav className="menu" aria-label="City">
            <Link to="/battle" className="btn big menu-dungeon">
              ⚔️ Dungeon
            </Link>
            <Link to="/guild" className="btn big">
              📜 Guild
            </Link>
            <Link to="/store" className="btn big">
              🛒 Store
            </Link>
            <Link to="/inventory" className="btn big">
              🎒 Inventory
            </Link>
            <Link to="/character" className="btn big">
              🧍 Character
            </Link>
          </nav>

          <section className="restart">
            {!confirmRestart ? (
              <button type="button" className="btn small ghost" onClick={() => setConfirmRestart(true)}>
                Restart with a new hero
              </button>
            ) : (
              <div className="panel">
                <p>Start a new hero? {hero.name} stays safe in the database, but this browser will forget it.</p>
                <div className="row">
                  <button type="button" className="btn small danger" onClick={restart}>
                    Yes, new hero
                  </button>
                  <button type="button" className="btn small ghost" onClick={() => setConfirmRestart(false)}>
                    Cancel
                  </button>
                </div>
              </div>
            )}
          </section>
        </>
      )}
    </main>
  );
}
