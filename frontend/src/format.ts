// Display helpers only: text and emoji for things the server sends. No game rules here.

/** "slime" -> "Slime" */
export function titleCase(text: string): string {
  return text ? text.charAt(0).toUpperCase() + text.slice(1).replace(/_/g, " ") : text;
}

/** Short readable effect of an item, built from the effect type and value the server sends. */
export function effectText(effectType: string, effectValue: number): string {
  switch (effectType) {
    case "heal_hp":
      return `Restores ${effectValue} HP`;
    case "full_heal":
      return "Restores all HP";
    case "attack_bonus":
      return `+${effectValue} attack`;
    case "defense_bonus":
      return `+${effectValue} defense`;
    case "max_hp_bonus":
      return `+${effectValue} max HP`;
    default:
      return effectValue ? `${titleCase(effectType)} ${effectValue}` : titleCase(effectType);
  }
}

/** Splits "name: must be ...; gender: ..." (the server's validation message) into one message per field. */
export function parseFieldErrors(message: string): Record<string, string> {
  const result: Record<string, string> = {};
  for (const part of message.split(";")) {
    const i = part.indexOf(":");
    if (i > 0) result[part.slice(0, i).trim()] = part.slice(i + 1).trim();
  }
  return result;
}
