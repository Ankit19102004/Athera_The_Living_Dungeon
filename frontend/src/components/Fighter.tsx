// A character sprite with the effects currently playing on top of it. The feet stand on the
// bottom edge of the box (the sheet's foot point), so fighters line up on the ground.
import { effects, type EffectName } from "../sprites/effects";
import { getSequence } from "../sprites/atlas";
import type { FighterDef } from "../sprites/bodies";
import SpriteAnimator from "./SpriteAnimator";

export interface ActiveEffect {
  id: number;
  name: EffectName;
}

interface Props {
  fighter: FighterDef;
  action: string; // key of fighter.animations
  scale: number;
  flip?: boolean;
  motion: boolean; // false = reduced motion: everything is a still picture, no effects
  effectList?: ActiveEffect[];
  onEffectEnd?: (id: number) => void;
}

export default function Fighter({ fighter, action, scale, flip = false, motion, effectList = [], onEffectEnd }: Props) {
  const anim = fighter.animations[action] ?? fighter.animations.idle;
  const first = getSequence(anim)[0];
  const height = first ? first.sourceH * scale : 0;
  return (
    <div
      className="sprite-slot"
      style={{
        // put the feet on the ground line and the foot point in the middle of the slot
        marginBottom: -(1 - fighter.pivot.y) * height,
        left: `${(0.5 - fighter.pivot.x) * 100}%`,
      }}
    >
      <SpriteAnimator
        className="fighter-sprite"
        anim={anim}
        scale={scale}
        flip={flip}
        frozen={!motion}
        style={fighter.tint ? { filter: fighter.tint } : undefined}
      />
      {motion &&
        effectList.map((e) => (
          <SpriteAnimator
            key={e.id}
            className="effect-sprite"
            anim={{ sheet: effects[e.name].sheet }}
            scale={effects[e.name].scale * (scale / 0.7)}
            style={{ position: "absolute", left: "50%", top: "50%", transform: "translate(-50%, -55%)", pointerEvents: "none" }}
            onEnd={() => onEffectEnd?.(e.id)}
          />
        ))}
    </div>
  );
}
