// Effect sheets (explosions, heals, shields...). Each plays once over a fighter.
import type { Sheet } from "./atlas";
import { sheet } from "./sheets";

export interface EffectDef {
  sheet: Sheet;
  scale: number;
}

const fx = (folder: string, name: string, scale: number): EffectDef => ({ sheet: sheet(folder, name), scale });

export const effects = {
  hitSpark: fx("effects", "effects-hit-spark", 0.4),
  slash: fx("effects", "effects-sword-slash", 0.45),
  explosion: fx("effects", "effects-explosion", 0.55),
  lightning: fx("effects", "effects-lightning", 0.5),
  fireball: fx("effects", "effects-fireball", 0.45),
  iceBurst: fx("effects", "effects-ice-burst", 0.45),
  shield: fx("effects-2", "effects-2-shield-bubble", 0.55),
  darkOrb: fx("effects-2", "effects-2-dark-orb", 0.45),
  smoke: fx("effects-2", "effects-2-smoke-puff", 0.5),
  heal: fx("effects-2", "effects-2-heal", 0.5),
  holyLight: fx("effects-2", "effects-2-holy-light", 0.5),
  magicCircle: fx("effects-2", "effects-2-magic-circle", 0.5),
  poisonCloud: fx("effects-2", "effects-2-poison-cloud", 0.45),
  tornado: fx("effects-2", "effects-2-tornado", 0.45),
  teleport: fx("effects-2", "effects-2-teleport", 0.45),
  waterSplash: fx("effects-2", "effects-2-water-splash", 0.4),
} satisfies Record<string, EffectDef>;

export type EffectName = keyof typeof effects;
