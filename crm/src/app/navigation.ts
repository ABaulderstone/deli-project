import {
  faBoxOpen,
  faEnvelope,
  faGauge,
  faStore,
  faTags,
  faUsers,
  type IconDefinition,
} from "@fortawesome/free-solid-svg-icons";
import type { Role } from "../features/auth/types";

export interface NavItem {
  to: string;
  label: string;
  icon: IconDefinition;
  /** match only the exact path (for "/"), not its children */
  end?: boolean;
  /** only these roles see it (UX only: the backend is the real guard); everyone if left out */
  roles?: Role[];
}

/** Primary navigation, in display order. */
export const navItems: NavItem[] = [
  { to: "/", label: "Dashboard", icon: faGauge, end: true },
  { to: "/categories", label: "Categories", icon: faTags },
  { to: "/products", label: "Products", icon: faBoxOpen },
  { to: "/enquiries", label: "Enquiries", icon: faEnvelope },
  { to: "/site", label: "Site details", icon: faStore },
  {
    to: "/users",
    label: "Users",
    icon: faUsers,
    roles: ["ADMIN", "MAINTAINER"],
  },
];

/** The items a role sees. */
export const navItemsFor = (role: Role | undefined) =>
  navItems.filter((item) => !item.roles || (role && item.roles.includes(role)));
