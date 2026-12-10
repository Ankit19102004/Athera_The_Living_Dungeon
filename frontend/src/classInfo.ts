// What the hero-creation screen shows for each class: a short description and the four powers a
// new hero starts with. This is display text only; the server decides the real powers.
export interface ClassInfo {
  name: string; // sent to the server as heroClass
  icon: string;
  tagline: string;
  description: string;
  role: string; // shown under the name on the character board
  lore: string[]; // short story paragraphs for the character board
  powers: { name: string; type: "damage" | "heal" | "guard" }[];
}

/** Find a class by the name the server sends (case-insensitive). */
export function classInfo(heroClass: string): ClassInfo | undefined {
  return CLASSES.find((c) => c.name.toLowerCase() === heroClass.toLowerCase());
}

export const CLASSES: ClassInfo[] = [
  {
    name: "Warrior",
    role: "Melee Damage Dealer",
    lore: [
      "Raised in the border forts, the Warrior learned that every wall falls to someone patient enough. Armour, a heavy blade and a stubborn heart are all that is needed.",
      "Now the Warrior climbs the Living Dungeon floor by floor, certain that whatever waits at the top can be cut down.",
    ],
    icon: "🛡️",
    tagline: "Tough front-liner",
    description: "Strong blows and a solid guard. The safest way to start the climb.",
    powers: [
      { name: "Slash", type: "damage" },
      { name: "Guard", type: "guard" },
      { name: "Power Strike", type: "damage" },
      { name: "Whirlwind", type: "damage" },
    ],
  },
  {
    name: "Mage",
    role: "Ranged Spellcaster",
    lore: [
      "A scholar who read one forbidden page too many. The Mage bends fire, frost and lightning, but the spells drain a body that was never built for fighting.",
      "The dungeon rearranges itself every night, and the Mage is determined to learn how, one spark at a time.",
    ],
    icon: "🧙",
    tagline: "Spell-slinging glass cannon",
    description: "Hits hard with fire, frost and lightning, but has little protection.",
    powers: [
      { name: "Magic Missile", type: "damage" },
      { name: "Fireball", type: "damage" },
      { name: "Frost Lance", type: "damage" },
      { name: "Lightning Bolt", type: "damage" },
    ],
  },
  {
    name: "Healer",
    role: "Support Healer",
    lore: [
      "Trained in the lantern temples, the Healer carries light into places that have forgotten it. Wounds close, shields rise, and patience wins long fights.",
      "Rumour says the dungeon feeds on despair, so the Healer walks in smiling.",
    ],
    icon: "🧝",
    tagline: "Patient survivor",
    description: "Mends wounds and shields herself while light magic wears the enemy down.",
    powers: [
      { name: "Smite", type: "damage" },
      { name: "Heal", type: "heal" },
      { name: "Holy Light", type: "damage" },
      { name: "Divine Shield", type: "guard" },
    ],
  },
  {
    name: "Rogue",
    role: "Agile Assassin",
    lore: [
      "A street thief with quick hands and a quicker exit plan. The Rogue never takes a fair fight when a dagger in the right place will do.",
      "The dungeon is full of locked treasure, and the Rogue has never met a lock that stayed closed.",
    ],
    icon: "🥷",
    tagline: "Quick and sneaky",
    description: "Fast stabs, poison and a sharp dodge for fights that need cunning.",
    powers: [
      { name: "Stab", type: "damage" },
      { name: "Backstab", type: "damage" },
      { name: "Poison Dart", type: "damage" },
      { name: "Evade", type: "guard" },
    ],
  },
];
