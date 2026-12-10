// Loads every sprite sheet under assets/sprites (CC0 art by SpriteCanvas, see assets/sprites/README.txt).
// Vite finds the files at build time; `sheet("swordsman", "swordsman-idle")` returns one image + atlas.
import type { Atlas, Sheet } from "./atlas";

const images = import.meta.glob("../assets/sprites/*/*.png", { eager: true, import: "default" }) as Record<string, string>;
const atlases = import.meta.glob("../assets/sprites/*/*.json", { eager: true, import: "default" }) as Record<string, Atlas>;

/** The sheet in `folder` called `name` (file name without extension). */
export function sheet(folder: string, name: string): Sheet {
  const base = `../assets/sprites/${folder}/${name}`;
  const image = images[`${base}.png`];
  const data = atlases[`${base}.json`];
  if (!image || !data) throw new Error(`Missing sprite sheet: ${folder}/${name}`);
  return { image, data };
}
