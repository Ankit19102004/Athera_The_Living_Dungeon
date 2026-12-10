// Error message for a failed request, with an optional "Try again" button.
// If the saved hero no longer exists (404 HERO_NOT_FOUND) it offers to start a new hero instead.
import { useNavigate } from "react-router-dom";
import type { ApiError } from "../api";
import { clearHeroId } from "../storage";

interface Props {
  error: ApiError | Error | { message: string };
  onRetry?: () => void;
}

export default function ErrorBox({ error, onRetry }: Props) {
  const navigate = useNavigate();
  const missingHero = "code" in error && error.code === "HERO_NOT_FOUND";
  return (
    <div className="error-box" role="alert">
      <strong>Oops!</strong> {error.message}
      <div className="row">
        {onRetry && !missingHero && (
          <button type="button" className="btn small" onClick={onRetry}>
            Try again
          </button>
        )}
        {missingHero && (
          <button
            type="button"
            className="btn small"
            onClick={() => {
              clearHeroId();
              navigate("/create");
            }}
          >
            Create a new hero
          </button>
        )}
      </div>
    </div>
  );
}
