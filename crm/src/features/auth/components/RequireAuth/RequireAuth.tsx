import { Navigate, Outlet, useLocation } from "react-router";
import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import Spinner from "../../../../ui/components/Spinner/Spinner";
import { useCurrentUser } from "../../hooks/auth-hooks";

/**
 * Route guard for every signed-in page. Signed out → /login?next=<where you were>. The backend is
 * the real guard: this only keeps signed-out visitors from seeing empty, failing pages.
 */
export default function RequireAuth() {
  const {
    data: user,
    isPending,
    isError,
    error,
    refetch,
    isFetching,
  } = useCurrentUser();
  const location = useLocation();

  if (isPending) {
    return (
      <div className="flex min-h-screen items-center justify-center">
        <Spinner size="lg" label="Checking your session" />
      </div>
    );
  }

  if (isError) {
    // not "signed out" (that resolves to null): the API is unreachable or failing
    return (
      <div className="mx-auto flex min-h-screen max-w-md flex-col justify-center gap-4 px-4">
        <Alert variant="error" title="Couldn't check your session">
          {error.message}
        </Alert>
        <div>
          <Button onClick={() => refetch()} disabled={isFetching}>
            {isFetching ? "Retrying…" : "Try again"}
          </Button>
        </div>
      </div>
    );
  }

  if (!user) {
    const next = encodeURIComponent(location.pathname + location.search);
    return <Navigate to={`/login?next=${next}`} replace />;
  }

  return <Outlet />;
}
