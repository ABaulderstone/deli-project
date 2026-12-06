import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import { NavLink, Outlet } from "react-router";
import UserMenu from "../../features/auth/components/UserMenu/UserMenu";
import { useCurrentUser } from "../../features/auth/hooks/auth-hooks";
import { navItemsFor } from "../navigation";

const linkClasses = ({ isActive }: { isActive: boolean }) =>
  `focus-visible:ring-accent/40 flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium transition-colors focus-visible:ring-2 focus-visible:outline-none ${
    isActive
      ? "bg-accent/10 text-accent"
      : "text-body hover:bg-accent/5 hover:text-heading"
  }`;

/**
 * Layout for every signed-in page: header, primary navigation, and the routed page in
 * <main>. Navigation is a sidebar from the md breakpoint and a horizontal bar below it.
 * NavLink sets aria-current="page" on the active item.
 */
export default function AppShell() {
  const { data: user } = useCurrentUser();
  return (
    <div className="flex min-h-screen flex-col md:flex-row">
      <aside className="border-line bg-surface border-b md:w-60 md:shrink-0 md:border-r md:border-b-0">
        <div className="flex flex-col gap-4 px-4 py-4 md:px-5 md:py-5">
          <p className="text-heading text-lg font-semibold">Deli CRM</p>
          <UserMenu />
        </div>
        <nav aria-label="Primary" className="px-2 pb-3 md:px-3">
          <ul className="flex gap-1 overflow-x-auto md:flex-col">
            {navItemsFor(user?.role).map((item) => (
              <li key={item.to}>
                <NavLink to={item.to} end={item.end} className={linkClasses}>
                  <FontAwesomeIcon icon={item.icon} className="w-4" />
                  {item.label}
                </NavLink>
              </li>
            ))}
          </ul>
        </nav>
      </aside>

      <main className="min-w-0 flex-1 px-4 py-6 sm:px-6 md:px-8">
        <Outlet />
      </main>
    </div>
  );
}
