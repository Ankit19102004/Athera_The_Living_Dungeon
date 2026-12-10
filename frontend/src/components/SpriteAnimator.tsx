// Plays one animation from a sprite sheet. A looping animation repeats; any other holds its last
// frame and calls onEnd. `frozen` (or a "still" animation) shows the first frame and never moves.
import { useEffect, useMemo, useRef, useState, type CSSProperties } from "react";
import { getSequence, type Animation } from "../sprites/atlas";

interface Props {
  anim: Animation;
  scale?: number;
  flip?: boolean;
  frozen?: boolean;
  fps?: number; // used when a frame has no duration
  onEnd?: () => void;
  className?: string;
  style?: CSSProperties;
}

export default function SpriteAnimator({ anim, scale = 1, flip = false, frozen = false, fps = 12, onEnd, className = "", style }: Props) {
  const sequence = useMemo(() => getSequence(anim), [anim]);
  const { image, data } = anim.sheet;
  const stopped = frozen || anim.still === true;
  const [step, setStep] = useState(0);
  const onEndRef = useRef(onEnd);
  onEndRef.current = onEnd;

  // restart when the animation changes
  useEffect(() => setStep(0), [anim]);

  useEffect(() => {
    if (stopped) return;
    const frame = sequence[step];
    if (!frame) return;
    const timer = window.setTimeout(() => {
      if (step + 1 < sequence.length) setStep(step + 1);
      else if (anim.loop) setStep(0);
      else onEndRef.current?.();
    }, frame.duration ?? 1000 / fps);
    return () => window.clearTimeout(timer);
  }, [step, sequence, anim.loop, fps, stopped]);

  const frame = sequence[stopped ? 0 : Math.min(step, sequence.length - 1)];
  if (!frame) return null;
  const sheetW = data.meta?.size?.w;
  const sheetH = data.meta?.size?.h;

  return (
    <div
      className={`sprite ${className}`}
      style={{ position: "relative", width: frame.sourceW * scale, height: frame.sourceH * scale, transform: flip ? "scaleX(-1)" : undefined, ...style }}
    >
      <div
        style={{
          position: "absolute",
          left: frame.offsetX * scale,
          top: frame.offsetY * scale,
          width: frame.w * scale,
          height: frame.h * scale,
          backgroundImage: `url(${image})`,
          backgroundRepeat: "no-repeat",
          backgroundPosition: `-${frame.x * scale}px -${frame.y * scale}px`,
          backgroundSize: sheetW && sheetH ? `${sheetW * scale}px ${sheetH * scale}px` : undefined,
        }}
      />
    </div>
  );
}
