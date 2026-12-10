// Sprite-sheet reading. Every sheet is a PNG plus a JSON "hash" atlas (SpriteCanvas / TexturePacker).
// These helpers turn the atlas into a flat, ordered list of frames and measure animations.

export interface AtlasFrame {
  frame: { x: number; y: number; w: number; h: number };
  spriteSourceSize?: { x: number; y: number; w: number; h: number };
  sourceSize?: { w: number; h: number };
  duration?: number; // ms
}

export interface Atlas {
  frames: Record<string, AtlasFrame> | (AtlasFrame & { filename?: string })[];
  meta?: { size?: { w: number; h: number }; cell?: { w: number; h: number }; pivot_px?: [number, number] };
}

/** One sheet: the image url and its atlas. */
export interface Sheet {
  image: string;
  data: Atlas;
}

/** One animation: a sheet, an optional inclusive frame range, and how it plays. */
export interface Animation {
  sheet: Sheet;
  range?: [number, number];
  loop?: boolean; // loops forever
  still?: boolean; // shows its first frame and never moves
  impact?: number; // 0..1: when in the animation the hit lands
}

export interface Frame {
  x: number;
  y: number;
  w: number;
  h: number;
  sourceW: number;
  sourceH: number;
  offsetX: number;
  offsetY: number;
  duration?: number;
}

const cache = new WeakMap<Atlas, Frame[]>();

/** All frames of a sheet, in order. */
export function parseFrames(data: Atlas): Frame[] {
  const cached = cache.get(data);
  if (cached) return cached;
  const raw = Array.isArray(data.frames) ? data.frames : Object.values(data.frames);
  const frames = raw.map((f) => {
    const r = f.frame;
    const source = f.sourceSize ?? { w: r.w, h: r.h };
    const offset = f.spriteSourceSize ?? { x: 0, y: 0 };
    return { x: r.x, y: r.y, w: r.w, h: r.h, sourceW: source.w, sourceH: source.h, offsetX: offset.x, offsetY: offset.y, duration: f.duration };
  });
  cache.set(data, frames);
  return frames;
}

/** The frames an animation plays. */
export function getSequence(anim: Animation): Frame[] {
  const frames = parseFrames(anim.sheet.data);
  const [from, to] = anim.range ?? [0, frames.length - 1];
  return frames.slice(from, to + 1);
}

/** Play time of an animation in ms. */
export function animationDuration(anim: Animation, fallbackFps = 12): number {
  return getSequence(anim).reduce((sum, f) => sum + (f.duration ?? 1000 / fallbackFps), 0);
}

/** Foot point of a sheet as 0..1 fractions of its cell (the character's "ground" position). */
export function pivotOf(sheet: Sheet): { x: number; y: number } {
  const cell = sheet.data.meta?.cell;
  const pivot = sheet.data.meta?.pivot_px;
  if (!cell || !pivot) return { x: 0.5, y: 1 };
  return { x: pivot[0] / cell.w, y: pivot[1] / cell.h };
}
