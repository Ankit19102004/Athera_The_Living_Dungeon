// Gives a screen the current hero id (RequireHero guarantees there is one).
import { useOutletContext } from "react-router-dom";

export interface HeroContext {
  heroId: number;
}

export function useHeroId(): number {
  return useOutletContext<HeroContext>().heroId;
}
