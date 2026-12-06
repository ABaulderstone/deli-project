import type { Role } from "../../types";

const labels: Record<Role, string> = {
  MAINTAINER: "Maintainer",
  ADMIN: "Admin",
  EDITOR: "Editor",
};

export const capitalizeRole = (role: Role): string => labels[role];
