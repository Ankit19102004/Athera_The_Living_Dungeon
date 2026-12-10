// How big to draw sprites: smaller on a phone so both fighters fit side by side.
import { useEffect, useState } from "react";

function scaleFor(width: number): number {
  if (width < 420) return 0.55;
  if (width < 700) return 0.75;
  if (width < 1000) return 0.95;
  return 1.15;
}

export function useViewScale(): number {
  const [scale, setScale] = useState(() => scaleFor(window.innerWidth));
  useEffect(() => {
    const onResize = () => setScale(scaleFor(window.innerWidth));
    window.addEventListener("resize", onResize);
    return () => window.removeEventListener("resize", onResize);
  }, []);
  return scale;
}
