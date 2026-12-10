// Screen 3: the battle. The hero picks one of 4 powers each turn (POST /battles). The server does all
// the maths; this screen only plays what came back: sprite animations and effects, hp bars, the log,
// and a victory or defeat panel.
// Order of a turn: the hero animation plays, the effect lands on the enemy, the enemy hp drops, then
// the enemy answers and the hero hp drops. The hero stands still until it acts. With
// prefers-reduced-motion nothing moves: the numbers simply update.
import { useRef, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { fight, getFloor, getHero } from "../api";
import Bar from "../components/Bar";
import ErrorBox from "../components/ErrorBox";
import Fighter, { type ActiveEffect } from "../components/Fighter";
import LearnPower from "../components/LearnPower";
import Loading from "../components/Loading";
import Portrait from "../components/Portrait";
import { titleCase } from "../format";
import { useEffectOnce } from "../hooks/useEffectOnce";
import { useHeroId } from "../hooks/useHeroId";
import { toApiError, useLoad } from "../hooks/useLoad";
import { useReducedMotion } from "../hooks/useReducedMotion";
import { useViewScale } from "../hooks/useViewScale";
import { animationDuration } from "../sprites/atlas";
import { enemyFighter, heroFighter } from "../sprites/bodies";
import type { EffectName } from "../sprites/effects";
import { powerLook } from "../sprites/powerFx";
import type { ApiError } from "../api";
import type { BattleResponse, Floor, Hero } from "../types";

const sleep = (ms: number) => new Promise<void>((resolve) => window.setTimeout(resolve, ms));
let effectId = 0;

interface Start {
  hero: Hero;
  floor: Floor;
}

export default function Battle() {
  const heroId = useHeroId();
  const navigate = useNavigate();
  const motion = !useReducedMotion();
  const viewScale = useViewScale();
  const start = useLoad<Start>(async () => {
    const [hero, floor] = await Promise.all([getHero(heroId), getFloor(heroId)]);
    return { hero, floor };
  }, [heroId]);

  const [hero, setHero] = useState<Hero | null>(null);
  const [heroHp, setHeroHp] = useState(0);
  const [enemyHp, setEnemyHp] = useState<number | null>(null); // unknown until the first turn
  const [enemyMax, setEnemyMax] = useState(0); // highest enemy hp seen (the server sends no max)
  const [turns, setTurns] = useState(0);
  const [log, setLog] = useState<string[]>([]);
  const [result, setResult] = useState<BattleResponse | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);
  const [heroAction, setHeroAction] = useState("idle");
  const [enemyAction, setEnemyAction] = useState("idle");
  const [heroHit, setHeroHit] = useState(false);
  const [enemyHit, setEnemyHit] = useState(false);
  const [fx, setFx] = useState<(ActiveEffect & { target: "hero" | "enemy" })[]>([]);
  const logEnd = useRef<HTMLLIElement | null>(null);

  // copy the loaded hero into local state, which the turns then update
  useEffectOnce(start.data, (data) => {
    setHero(data.hero);
    setHeroHp(data.hero.hp);
  });

  const floor = start.data?.floor;
  const enemyType = floor?.enemyType ?? "";
  const isBoss = enemyType === "boss";
  const finished = result !== null;
  const enemy = enemyFighter(enemyType || "mushroom");
  const heroDef = heroFighter(hero?.heroClass ?? "warrior");
  const enemyName = enemyType ? titleCase(enemyType) : "Enemy";

  const addFx = (target: "hero" | "enemy", name: EffectName) => setFx((l) => [...l, { id: ++effectId, name, target }]);
  const removeFx = (id: number) => setFx((l) => l.filter((e) => e.id !== id));

  /** Play the animations of one turn while the numbers update at the moment of impact. */
  async function playTurn(res: BattleResponse, powerName: string, powerType: string) {
    const look = powerLook(powerName, powerType);
    const anim = heroDef.animations[look.anim];
    const time = anim.loop ? 500 : animationDuration(anim);
    const impact = anim.impact ?? 0.5;

    // 1. the hero acts
    setHeroAction(look.anim);
    if (look.target === "self") addFx("hero", look.effect);
    await sleep(time * impact);
    if (look.target === "enemy") {
      addFx("enemy", look.effect);
      setEnemyAction("hurt");
      setEnemyHit(true);
    }
    setEnemyHp(res.enemyHp);
    await sleep(time * (1 - impact));
    setHeroAction("idle");
    setEnemyHit(false);

    // 2. the enemy falls...
    if (res.won) {
      setEnemyAction("defeated");
      await sleep(1100);
      return;
    }
    // 3. ...or answers
    setEnemyAction("idle");
    await sleep(250);
    setEnemyAction("attack");
    addFx("hero", enemy.attackEffect);
    await sleep(350);
    setHeroHit(true);
    setHeroHp(res.heroHp);
    await sleep(450);
    setEnemyAction("idle");
    setHeroHit(false);
    if (res.lost) {
      setHeroAction("defeated");
      await sleep(800);
    }
  }

  async function usePower(power: string) {
    if (!hero || busy || finished) return;
    const chosen = hero.activePowers.find((p) => p.name === power);
    setBusy(true);
    setError(null);
    try {
      const res = await fight(heroId, power);
      if (motion) await playTurn(res, power, chosen?.type ?? "damage");
      else {
        setEnemyHp(res.enemyHp); // reduced motion: just update the numbers
        setHeroHp(res.heroHp);
        if (res.lost) setHeroAction("defeated");
        if (res.won) setEnemyAction("defeated");
      }
      setHeroHp(res.heroHp);
      setEnemyHp(res.enemyHp);
      setEnemyMax((m) => Math.max(m, res.enemyHp));
      setTurns(res.turn);
      setLog((l) => [...l, `Turn ${res.turn}: ${res.summary}`, ...(res.enemySummary ? [res.enemySummary] : [])]);
      setHero((h) => (h ? { ...h, hp: res.heroHp, maxHp: res.heroMaxHp } : h));
      if (res.status !== "ONGOING") setResult(res);
      setHero(await getHero(heroId)); // new level / powers / coins, or fresh cooldowns
    } catch (e) {
      setError(toApiError(e));
    } finally {
      setBusy(false);
      logEnd.current?.scrollIntoView?.({ block: "nearest" });
    }
  }

  const heroDown = hero !== null && hero.hp <= 0 && !finished;
  const tag = result ? (result.won ? "Victory" : "Defeat") : turns === 0 ? "Fight!" : `Turn ${turns}`;

  return (
    <main className="screen screen-wide stage-page battle-page">
      <header className="topbar">
        <Link to="/" className="icon-btn" aria-label="Back to city">
          ←
        </Link>
        <h1 className="topbar-title">Dungeon</h1>
      </header>
      {start.loading && !hero && <Loading text="Entering the dungeon…" />}
      {start.error && <ErrorBox error={start.error} onRetry={start.reload} />}

      {hero && floor && (
        <>
          {/* fighting-game status bar: hero left, floor emblem in the middle, enemy right */}
          <section className="hud" aria-label="Battle status">
            <div className="hud-side hud-left">
              <Portrait fighter={heroDef} size={44} />
              <div className="hud-bars">
                <span className="hud-name">{hero.name}</span>
                <Bar value={heroHp} max={hero.maxHp} label="Hero HP" text={`HP ${heroHp} / ${hero.maxHp}`} kind="hp" />
              </div>
            </div>
            <div className="hud-center" aria-label={`Floor ${floor.floor}`}>
              <span className="hud-center-inner">
                <small>FLOOR</small>
                <strong>{floor.floor}</strong>
              </span>
            </div>
            <div className="hud-side hud-right">
              <div className="hud-bars">
                <span className="hud-name">{enemyName}</span>
                {enemyHp === null ? (
                  <Bar value={1} max={1} label="Enemy HP" text="HP ???" kind="enemy" />
                ) : (
                  <Bar value={enemyHp} max={Math.max(enemyMax, 1)} label="Enemy HP" text={`HP ${enemyHp}`} kind="enemy" />
                )}
              </div>
              <Portrait fighter={enemy} size={44} />
            </div>
          </section>

          {/* the field: both fighters stand on the same stage as the character board */}
          <section className="battlefield" aria-label="Battle">
            <div className="turn-tag" aria-live="polite">
              {tag}
            </div>
            <div className={`fighter-slot fighter-left${heroHit ? " is-hit" : ""}${heroAction !== "idle" && heroAction !== "defeated" ? " is-acting" : ""}${heroAction === "defeated" ? " is-defeated" : ""}`}>
              <Fighter
                fighter={heroDef}
                action={heroAction}
                scale={heroDef.scale * viewScale}
                motion={motion}
                effectList={fx.filter((e) => e.target === "hero")}
                onEffectEnd={removeFx}
              />
              <div className="figure-shadow" aria-hidden="true" />
            </div>
            <div className={`fighter-slot fighter-right${enemyHit ? " is-hit" : ""}`}>
              <Fighter
                fighter={enemy}
                action={enemyAction}
                scale={enemy.scale * viewScale}
                motion={motion}
                effectList={fx.filter((e) => e.target === "enemy")}
                onEffectEnd={removeFx}
              />
              <div className="figure-shadow" aria-hidden="true" />
            </div>
          </section>

          {isBoss && (
            <section className="panel panel-accent" role="status">
              <h2>The Boss awaits…</h2>
              <p>The boss fight on floor 100 is not built yet. Come back in a later version!</p>
              <Link to="/" className="btn">
                Return to city
              </Link>
            </section>
          )}

          {/* powers */}
          {!isBoss && !finished && (
            <section aria-label="Powers">
              {heroDown && <p className="notice">Your hero has no HP left. Use a potion from the Inventory to get back up.</p>}
              <div className="power-grid">
                {hero.activePowers.map((p) => {
                  const cooling = p.cooldownRemaining > 0;
                  return (
                    <button
                      key={p.slot}
                      type="button"
                      className={`btn power power-${p.type}`}
                      disabled={busy || cooling || heroDown}
                      onClick={() => usePower(p.name)}
                    >
                      <span className="power-name">{p.name}</span>
                      <span className="power-meta">
                        {cooling ? `Cooldown: ${p.cooldownRemaining} turn${p.cooldownRemaining > 1 ? "s" : ""}` : titleCase(p.type)}
                      </span>
                    </button>
                  );
                })}
              </div>
              {busy && <Loading text="The enemy ponders…" />}
            </section>
          )}

          {error && <ErrorBox error={error} />}

          {/* victory / defeat */}
          {result?.won && (
            <section className="panel panel-win" role="status">
              <h2 className="burst">Victory!</h2>
              <ul className="reward-list">
                <li>⭐ +{result.xpGained} XP</li>
                <li>🪙 +{result.coinsGained} coins</li>
                {result.levelsGained > 0 && <li>🎉 Level up! (+{result.levelsGained})</li>}
                {result.loot && (
                  <li>
                    🎁 Loot: {result.loot.name} ({result.loot.type})
                  </li>
                )}
              </ul>
              {result.questUpdates.length > 0 && (
                <>
                  <h3>Quests</h3>
                  <ul className="reward-list">
                    {result.questUpdates.map((q) => (
                      <li key={q.questId}>
                        {q.completed ? "✅" : "📜"} {q.title}: {q.progress}/{q.target}
                        {q.completed && q.reward ? ` — reward: ${q.reward}` : ""}
                      </li>
                    ))}
                  </ul>
                </>
              )}
              {hero.powersToLearn > 0 && <LearnPower hero={hero} onLearned={setHero} />}
              <button type="button" className="btn big" onClick={() => navigate("/")}>
                Continue
              </button>
            </section>
          )}
          {result?.lost && (
            <section className="panel panel-lose" role="status">
              <h2 className="burst">Defeated…</h2>
              <p>Your hero fell. Rest in the city and try again.</p>
              <button type="button" className="btn big" onClick={() => navigate("/")}>
                Return to city
              </button>
            </section>
          )}

          {/* battle log */}
          <section className="panel" aria-label="Battle log">
            <h2>Battle log</h2>
            <ol className="log" aria-live="polite">
              {log.length === 0 && <li className="muted">Choose a power to strike first.</li>}
              {log.map((line, i) => (
                <li key={i}>{line}</li>
              ))}
              <li ref={logEnd} aria-hidden="true" />
            </ol>
          </section>
        </>
      )}
    </main>
  );
}
