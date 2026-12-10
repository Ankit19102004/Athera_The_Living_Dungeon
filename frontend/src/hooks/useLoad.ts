// Small data-loading hook: runs `loader` when the screen opens (and when `deps` change) and
// reports loading / error / data. `reload()` fetches again; `setData` lets a screen apply a
// fresh answer it already has (for example the inventory returned by a buy request).
import { useCallback, useEffect, useState } from "react";
import { ApiError } from "../api";

export interface LoadState<T> {
  data: T | null;
  loading: boolean;
  error: ApiError | null;
  reload: () => void;
  setData: (value: T) => void;
}

/** Turn anything thrown into an ApiError so screens can show one kind of message. */
export function toApiError(e: unknown): ApiError {
  return e instanceof ApiError ? e : new ApiError(0, "UNKNOWN", e instanceof Error ? e.message : "Something went wrong.");
}

export function useLoad<T>(loader: () => Promise<T>, deps: ReadonlyArray<unknown>): LoadState<T> {
  const [data, setDataState] = useState<T | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<ApiError | null>(null);
  const [tick, setTick] = useState(0);

  useEffect(() => {
    let cancelled = false; // ignore the answer if the screen closed or a newer load started
    setLoading(true);
    setError(null);
    loader()
      .then((value) => {
        if (!cancelled) setDataState(value);
      })
      .catch((e) => {
        if (!cancelled) setError(toApiError(e));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, tick]);

  const reload = useCallback(() => setTick((t) => t + 1), []);
  const setData = useCallback((value: T) => setDataState(value), []);
  return { data, loading, error, reload, setData };
}
