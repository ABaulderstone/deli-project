import {
  faBoxOpen,
  faGauge,
  faTags,
  type IconDefinition,
} from "@fortawesome/free-solid-svg-icons";

export interface NavItem {
  to: string;
  label: string;
  icon: IconDefinition;
  /** match only the exact path (for "/"), not its children */
  end?: boolean;
}

/**
 * Primary navigation, in display order. Role-based hiding (e.g. admin-only "Users") arrives
 * with auth in Phase 2: that's UX only, the backend remains the real guard.
 */
export const navItems: NavItem[] = [
  { to: "/", label: "Dashboard", icon: faGauge, end: true },
  { to: "/categories", label: "Categories", icon: faTags },
  { to: "/products", label: "Products", icon: faBoxOpen },
];
