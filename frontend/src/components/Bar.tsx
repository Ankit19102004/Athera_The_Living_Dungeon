// A filled bar used for hp, xp and quest progress. `kind` only picks the colour.
interface Props {
  value: number;
  max: number;
  label: string; // accessible name, e.g. "Hero HP"
  text?: string; // text written on the bar; defaults to "value / max"
  kind?: "hp" | "xp" | "quest" | "enemy";
}

export default function Bar({ value, max, label, text, kind = "hp" }: Props) {
  const pct = max > 0 ? Math.max(0, Math.min(100, (value / max) * 100)) : 0;
  return (
    <div
      className={`bar bar-${kind}`}
      role="progressbar"
      aria-label={label}
      aria-valuemin={0}
      aria-valuemax={max}
      aria-valuenow={value}
    >
      <div className="bar-fill" style={{ width: `${pct}%` }} />
      <span className="bar-text">{text ?? `${value} / ${max}`}</span>
    </div>
  );
}
