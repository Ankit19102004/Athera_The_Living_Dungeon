// Runs `run(value)` whenever `value` changes to a non-null value (used to copy loaded data into
// local state that a screen then edits).
import { useEffect } from "react";

export function useEffectOnce<T>(value: T | null, run: (value: T) => void): void {
  useEffect(() => {
    if (value !== null) run(value);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [value]);
}
