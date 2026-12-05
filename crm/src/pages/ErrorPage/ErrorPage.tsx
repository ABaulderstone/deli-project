import { Link, useRouteError } from "react-router";
import Alert from "../../ui/components/Alert/Alert";

/**
 * Route errorElement: shown instead of React Router's default developer screen when a page
 * throws while rendering. Rendered without the AppShell, because the shell itself may be
 * what failed.
 */
export default function ErrorPage() {
  const error = useRouteError();
  if (import.meta.env.DEV) console.error(error);

  return (
    <div className="mx-auto max-w-xl px-4 py-12">
      <h1 className="mb-4 text-2xl font-semibold">Something went wrong</h1>
      <Alert variant="error">
        This page failed to load. Try again, or go back to the dashboard.
      </Alert>
      <Link
        to="/"
        className="text-accent mt-4 inline-block text-sm font-medium underline-offset-4 hover:underline"
      >
        Back to the dashboard
      </Link>
    </div>
  );
}
