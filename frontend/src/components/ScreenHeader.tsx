// Title of a screen with a "Back to city" link.
import { Link } from "react-router-dom";

export default function ScreenHeader({ title, backTo = "/" }: { title: string; backTo?: string | null }) {
  return (
    <header className="screen-header">
      <h1>{title}</h1>
      {backTo && (
        <Link to={backTo} className="btn small ghost">
          ← City
        </Link>
      )}
    </header>
  );
}
