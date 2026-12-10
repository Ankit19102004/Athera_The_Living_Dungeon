// A small round picture of a character: the first frame of its idle animation, cropped around the
// feet and body. Used on the creation cards, the city card and the battle status bar.
import { getSequence } from "../sprites/atlas";
import type { FighterDef } from "../sprites/bodies";
import SpriteAnimator from "./SpriteAnimator";

interface Props {
  fighter: FighterDef;
  size?: number; // box size in px
  flip?: boolean;
}

export default function Portrait({ fighter, size = 72, flip = false }: Props) {
  const anim = fighter.animations.idle;
  const cell = getSequence(anim)[0];
  const cellW = cell?.sourceW ?? 256;
  const cellH = cell?.sourceH ?? 256;
  const scale = (fighter.zoom * size) / cellH; // the sprite cell, enlarged around the face
  return (
    <div className="portrait" style={{ width: size, height: size }} aria-hidden="true">
      <div
        style={{
          position: "absolute",
          left: size / 2 - fighter.focusX * cellW * scale,
          top: size / 2 - fighter.focusY * cellH * scale,
          transform: flip ? "scaleX(-1)" : undefined,
        }}
      >
        <SpriteAnimator anim={anim} scale={scale} frozen style={fighter.tint ? { filter: fighter.tint } : undefined} />
      </div>
    </div>
  );
}
