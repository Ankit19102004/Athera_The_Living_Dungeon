// The stage behind every screen, drawn like the character-board reference: a light lilac page with a
// big purple diagonal band that fades to lilac at the bottom, a darker edge stripe, faint
// diamonds and a soft glow under the characters. Fixed to the window; colours come from CSS variables.
export default function StageBackground() {
  return (
    <svg className="stage-bg" viewBox="0 0 1000 625" preserveAspectRatio="xMidYMid slice" aria-hidden="true" focusable="false">
      <defs>
        <linearGradient id="stg-base" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" style={{ stopColor: "var(--stg-base-top)" }} />
          <stop offset="1" style={{ stopColor: "var(--stg-base-bottom)" }} />
        </linearGradient>
        <linearGradient id="stg-band" x1="0.75" y1="0" x2="0.35" y2="1">
          <stop offset="0" style={{ stopColor: "var(--stg-band-top)" }} />
          <stop offset="0.55" style={{ stopColor: "var(--stg-band-mid)" }} />
          <stop offset="1" style={{ stopColor: "var(--stg-band-bottom)" }} />
        </linearGradient>
        <linearGradient id="stg-edge" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" style={{ stopColor: "var(--stg-edge)", stopOpacity: 0.85 }} />
          <stop offset="1" style={{ stopColor: "var(--stg-edge)", stopOpacity: 0 }} />
        </linearGradient>
        <radialGradient id="stg-glow" cx="0.5" cy="0.5" r="0.5">
          <stop offset="0" style={{ stopColor: "var(--stg-glow)", stopOpacity: 0.9 }} />
          <stop offset="1" style={{ stopColor: "var(--stg-glow)", stopOpacity: 0 }} />
        </radialGradient>
        <path id="stg-star" d="M0 -26 L7 -7 L26 0 L7 7 L0 26 L-7 7 L-26 0 L-7 -7 Z" />
      </defs>

      <rect width="1000" height="625" fill="url(#stg-base)" />
      {/* soft light behind the characters */}
      <ellipse cx="470" cy="430" rx="380" ry="260" fill="url(#stg-glow)" />
      {/* the purple band, from the top right to the bottom left */}
      <polygon points="590,0 960,0 660,625 215,625" fill="url(#stg-band)" />
      {/* the darker stripe along its left edge */}
      <polygon points="590,0 668,0 290,625 215,625" fill="url(#stg-edge)" />
      {/* faint diamonds */}
      <g style={{ fill: "var(--stg-star)" }} opacity="0.55">
        <use href="#stg-star" transform="translate(655 120) scale(1.6)" />
        <use href="#stg-star" transform="translate(520 330) scale(1)" />
        <use href="#stg-star" transform="translate(760 330) scale(2.1)" />
        <use href="#stg-star" transform="translate(430 90) scale(0.7)" />
      </g>
      {/* a glossy floor under the fighters */}
      <ellipse cx="480" cy="640" rx="520" ry="110" style={{ fill: "var(--stg-floor)" }} opacity="0.55" />
    </svg>
  );
}
