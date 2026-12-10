// Route guard: screens inside it need a chosen hero. Without one, go to hero creation.
import { Navigate, Outlet } from "react-router-dom";
import { getHeroId } from "../storage";
import type { HeroContext } from "../hooks/useHeroId";

export default function RequireHero() {
  const heroId = getHeroId();
  if (heroId === null) return <Navigate to="/create" replace />;
  const context: HeroContext = { heroId };
  return <Outlet context={context} />;
}
