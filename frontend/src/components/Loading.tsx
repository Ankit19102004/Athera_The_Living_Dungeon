// Loading state shown while a request is running.
export default function Loading({ text = "Loading…" }: { text?: string }) {
  return (
    <div className="loading" role="status" aria-live="polite">
      <span className="loading-dots" aria-hidden="true">
        ●●●
      </span>
      <span>{text}</span>
    </div>
  );
}
