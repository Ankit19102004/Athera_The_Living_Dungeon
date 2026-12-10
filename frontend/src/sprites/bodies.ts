// The characters. Heroes use the swordsman and moss-knight sheets, enemies use slime, goblin,
// golem and mushroom. Heroes face right, enemies face left. A "fighter" bundles a body's
// animations with its size, colour tint and foot point.
import { pivotOf, type Animation } from "./atlas";
import type { EffectName } from "./effects";
import { sheet } from "./sheets";

export interface FighterDef {
  animations: Record<string, Animation>;
  scale: number; // size on the battlefield
  portraitScale: number; // size on the character board
  focusX: number; // same, horizontally
  focusY: number; // where the face/body centre is in the cell (0 top .. 1 bottom), for small portraits
  zoom: number; // portrait zoom: cell height as a multiple of the portrait box
  tint?: string; // CSS filter
  pivot: { x: number; y: number };
}

// ---- heroes ----------------------------------------------------------------
const sw = (name: string) => sheet("swordsman", `swordsman-${name}`);
const mk = (name: string) => sheet("moss-knight", `moss-knight-${name}`);

/** Animation set of the swordsman. The hero stands STILL (first frame) until it acts. */
function swordsmanAnimations(): Record<string, Animation> {
  return {
    idle: { sheet: sw("idle"), range: [0, 0], still: true },
    idleLoop: { sheet: sw("idle"), loop: true },
    thrust: { sheet: sw("attack"), range: [0, 10], impact: 0.5 },
    slash: { sheet: sw("attack"), range: [11, 24], impact: 0.75 },
    skill: { sheet: sw("skill"), impact: 0.45 },
    cast: { sheet: sw("skill"), range: [0, 7], impact: 0.8 },
    guard: { sheet: sw("idle"), range: [0, 8] },
    roll: { sheet: sw("jump"), impact: 0.6 },
    hurt: { sheet: sw("idle"), range: [0, 0], still: true },
    defeated: { sheet: sw("idle"), range: [0, 0], still: true },
  };
}

function mossKnightAnimations(): Record<string, Animation> {
  return {
    idle: { sheet: mk("idle"), range: [0, 0], still: true },
    idleLoop: { sheet: mk("idle"), loop: true },
    thrust: { sheet: mk("attack"), impact: 0.6 },
    slash: { sheet: mk("attack"), impact: 0.6 },
    skill: { sheet: mk("attack"), impact: 0.6 },
    cast: { sheet: mk("jump"), impact: 0.6 },
    guard: { sheet: mk("idle"), range: [0, 5] },
    roll: { sheet: mk("roll"), impact: 0.7 },
    hurt: { sheet: mk("idle"), range: [0, 0], still: true },
    defeated: { sheet: mk("idle"), range: [0, 0], still: true },
  };
}

const swordsmanAnims = swordsmanAnimations();
const mossKnightAnims = mossKnightAnimations();

const HEROES: Record<string, FighterDef> = {
  warrior: { animations: swordsmanAnims, scale: 0.7, portraitScale: 1.4, focusX: 0.52, focusY: 0.21, zoom: 3.6, pivot: pivotOf(sw("idle")) },
  mage: { animations: swordsmanAnims, scale: 0.7, portraitScale: 1.4, focusX: 0.52, focusY: 0.21, zoom: 3.6, tint: "hue-rotate(200deg) saturate(1.2)", pivot: pivotOf(sw("idle")) },
  healer: { animations: mossKnightAnims, scale: 0.75, portraitScale: 1.4, focusX: 0.58, focusY: 0.14, zoom: 3.6, tint: "hue-rotate(40deg) brightness(1.1)", pivot: pivotOf(mk("idle")) },
  rogue: { animations: mossKnightAnims, scale: 0.75, portraitScale: 1.4, focusX: 0.58, focusY: 0.14, zoom: 3.6, pivot: pivotOf(mk("idle")) },
};

/** The fighter drawn for a hero class (name as the server sends it). */
export function heroFighter(heroClass: string): FighterDef {
  return HEROES[heroClass.toLowerCase()] ?? HEROES.warrior;
}

// ---- enemies ---------------------------------------------------------------
function enemyBody(folder: string, scale: number, tint?: string): FighterDef {
  const s = (n: string) => sheet(folder, `${folder}-${n}`);
  return {
    animations: {
      idle: { sheet: s("idle"), loop: true },
      hurt: { sheet: s("hurt") },
      attack: { sheet: s("idle"), loop: true },
      defeated: { sheet: s("death") },
    },
    scale,
    portraitScale: scale * 1.4,
    focusX: pivotOf(s("idle")).x,
    focusY: 0.55,
    zoom: 1.9,
    tint,
    pivot: pivotOf(s("idle")),
  };
}

// Server enemy types -> the sprites we have. Goblin, golem and tints stand in for the others.
const ENEMIES: Record<string, FighterDef & { attackEffect: EffectName }> = {
  slime: { ...enemyBody("slime", 1.3), attackEffect: "waterSplash" },
  skeleton: { ...enemyBody("goblin", 0.9, "grayscale(1) brightness(1.3) contrast(1.05)"), attackEffect: "hitSpark" },
  demon: { ...enemyBody("golem", 0.85, "sepia(1) saturate(4) hue-rotate(-40deg)"), attackEffect: "explosion" },
  dragon: { ...enemyBody("golem", 1.0, "sepia(1) saturate(3) hue-rotate(70deg)"), attackEffect: "explosion" },
  boss: { ...enemyBody("golem", 1.05, "grayscale(0.6) brightness(0.55) hue-rotate(220deg)"), attackEffect: "darkOrb" },
  mushroom: { ...enemyBody("mushroom", 1.15), attackEffect: "poisonCloud" },
};

/** The fighter drawn for an enemy type (unknown types get the mushroom). */
export function enemyFighter(enemyType: string): FighterDef & { attackEffect: EffectName } {
  return ENEMIES[enemyType.toLowerCase()] ?? ENEMIES.mushroom;
}
