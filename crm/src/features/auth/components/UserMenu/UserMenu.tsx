import { capitalizeRole } from "./role-label";
import { Link } from "react-router";
import Button from "../../../../ui/components/Button/Button";
import { textLinkClasses } from "../../../../ui/styles/link";
import { useCurrentUser, useLogout } from "../../hooks/auth-hooks";

/** Who's signed in, plus "Sign out". Rendered inside the AppShell, so a user is always present. */
export default function UserMenu() {
  const { data: user } = useCurrentUser();
  const logout = useLogout();
  if (!user) return null;

  return (
    <div className="flex items-center justify-between gap-3">
      <div className="min-w-0">
        <p className="text-heading truncate text-sm font-medium">{user.name}</p>
        <p className="text-xs">
          {capitalizeRole(user.role)} ·{" "}
          <Link to="/profile" className={textLinkClasses}>
            Your profile
          </Link>
        </p>
      </div>
      <Button
        variant="secondary"
        onClick={() => logout.mutate()}
        disabled={logout.isPending}
      >
        {logout.isPending ? "Signing out…" : "Sign out"}
      </Button>
    </div>
  );
}
