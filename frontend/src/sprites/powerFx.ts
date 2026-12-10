// Which animation and effect to show for each power. Display only: what a power DOES comes from
// the server. Unknown powers fall back to a look based on their type (damage, heal, guard).
import type { EffectName } from "./effects";

export interface PowerLook {
  anim: "thrust" | "slash" | "skill" | "cast" | "guard" | "roll";
  effect: EffectName;
  target: "enemy" | "self"; // where the effect plays
}

const L = (anim: PowerLook["anim"], effect: EffectName, target: PowerLook["target"] = "enemy"): PowerLook => ({ anim, effect, target });

const BY_NAME: Record<string, PowerLook> = {
  // Warrior
  Slash: L("slash", "slash"),
  Guard: L("guard", "shield", "self"),
  "Power Strike": L("thrust", "hitSpark"),
  Whirlwind: L("slash", "tornado"),
  "Shield Bash": L("thrust", "hitSpark"),
  "Iron Skin": L("guard", "shield", "self"),
  Berserk: L("skill", "explosion"),
  Earthquake: L("skill", "explosion"),
  // Mage
  "Magic Missile": L("cast", "darkOrb"),
  Fireball: L("cast", "fireball"),
  "Frost Lance": L("cast", "iceBurst"),
  "Lightning Bolt": L("cast", "lightning"),
  "Arcane Shield": L("guard", "magicCircle", "self"),
  "Mana Drain": L("guard", "heal", "self"),
  Meteor: L("skill", "explosion"),
  "Chain Lightning": L("cast", "lightning"),
  // Healer
  Smite: L("thrust", "holyLight"),
  Heal: L("guard", "heal", "self"),
  "Holy Light": L("thrust", "holyLight"),
  "Divine Shield": L("guard", "shield", "self"),
  Renew: L("guard", "heal", "self"),
  "Greater Heal": L("guard", "heal", "self"),
  Radiance: L("slash", "holyLight"),
  Sanctuary: L("guard", "shield", "self"),
  // Rogue
  Stab: L("thrust", "hitSpark"),
  Backstab: L("roll", "slash"),
  "Poison Dart": L("cast", "poisonCloud"),
  Evade: L("roll", "smoke", "self"),
  "Smoke Bomb": L("guard", "smoke", "self"),
  Bandage: L("guard", "heal", "self"),
  "Fan of Knives": L("slash", "hitSpark"),
  Assassinate: L("roll", "teleport"),
};

/** The look of a power, by name, then by type. */
export function powerLook(name: string, type: string): PowerLook {
  const known = BY_NAME[name];
  if (known) return known;
  if (type === "heal") return L("guard", "heal", "self");
  if (type === "guard") return L("guard", "shield", "self");
  return L("thrust", "hitSpark");
}
