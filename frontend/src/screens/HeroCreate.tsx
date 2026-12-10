// Screen 1: hero creation. Name, gender and class (with a short description and starting powers).
// Submits POST /api/heroes, shows the server's validation errors next to the right field, and on
// success remembers the hero id and goes to the city.
import { FormEvent, useState } from "react";
import { useNavigate } from "react-router-dom";
import { createHero } from "../api";
import { CLASSES } from "../classInfo";
import ErrorBox from "../components/ErrorBox";
import Portrait from "../components/Portrait";
import { GAME_NAME, GAME_SUBTITLE, GAME_TAGLINE } from "../config";
import { heroFighter } from "../sprites/bodies";
import { parseFieldErrors } from "../format";
import { toApiError } from "../hooks/useLoad";
import { setHeroId } from "../storage";
import type { ApiError } from "../api";

export default function HeroCreate() {
  const navigate = useNavigate();
  const [name, setName] = useState("");
  const [gender, setGender] = useState("");
  const [heroClass, setHeroClass] = useState("");
  const [busy, setBusy] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [error, setError] = useState<ApiError | null>(null);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    setFieldErrors({});
    try {
      const hero = await createHero({ name: name.trim(), gender, heroClass });
      setHeroId(hero.id);
      navigate("/");
    } catch (err) {
      const apiError = toApiError(err);
      const fields = apiError.code === "VALIDATION_ERROR" ? parseFieldErrors(apiError.message) : {};
      if (Object.keys(fields).length > 0) setFieldErrors(fields);
      else setError(apiError); // not a field problem: show it above the button
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="screen">
      <h1 className="title">{GAME_NAME}</h1>
      <h2 className="logo-sub">{GAME_SUBTITLE}</h2>
      <p className="subtitle">{GAME_TAGLINE}</p>
      <p className="muted">Create your hero</p>

      <form onSubmit={submit} noValidate>
        {/* name */}
        <section className="panel">
          <label htmlFor="hero-name" className="field-label">
            Name
          </label>
          <input
            id="hero-name"
            type="text"
            value={name}
            maxLength={40}
            autoComplete="off"
            aria-invalid={!!fieldErrors.name}
            aria-describedby={fieldErrors.name ? "err-name" : undefined}
            onChange={(e) => setName(e.target.value)}
            placeholder="1 to 40 characters"
          />
          {fieldErrors.name && (
            <p id="err-name" className="field-error" role="alert">
              {fieldErrors.name}
            </p>
          )}
        </section>

        {/* gender */}
        <fieldset className="panel choice-group">
          <legend>Gender</legend>
          <div className="choice-row">
            {["male", "female"].map((g) => (
              <label key={g} className={`choice${gender === g ? " is-selected" : ""}`}>
                <input type="radio" name="gender" value={g} checked={gender === g} onChange={() => setGender(g)} />
                {g === "male" ? "Male" : "Female"}
              </label>
            ))}
          </div>
          {fieldErrors.gender && (
            <p className="field-error" role="alert">
              {fieldErrors.gender}
            </p>
          )}
        </fieldset>

        {/* class cards */}
        <fieldset className="choice-group class-group">
          <legend>Class</legend>
          <div className="class-grid">
            {CLASSES.map((c) => (
              <label key={c.name} className={`panel class-card${heroClass === c.name ? " is-selected" : ""}`}>
                <input
                  type="radio"
                  name="heroClass"
                  value={c.name}
                  checked={heroClass === c.name}
                  onChange={() => setHeroClass(c.name)}
                />
                <span className="class-head">
                  <Portrait fighter={heroFighter(c.name)} size={72} />
                  <span>
                    <span className="class-name">{c.name}</span>
                    <span className="muted block">{c.tagline}</span>
                  </span>
                </span>
                <span className="block">{c.description}</span>
                <span className="block muted small-text">Starting powers</span>
                <span className="chips">
                  {c.powers.map((p) => (
                    <span key={p.name} className={`chip chip-${p.type}`}>
                      {p.name}
                    </span>
                  ))}
                </span>
              </label>
            ))}
          </div>
          {fieldErrors.heroClass && (
            <p className="field-error" role="alert">
              {fieldErrors.heroClass}
            </p>
          )}
        </fieldset>

        {error && <ErrorBox error={error} />}
        <button type="submit" className="btn big" disabled={busy}>
          {busy ? "Creating…" : "Begin the adventure"}
        </button>
      </form>
    </main>
  );
}
