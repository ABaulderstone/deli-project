import type { Role } from "../../types";

const labels: Record<Role, string> = { ADMIN: "Admin", EDITOR: "Editor" };

export const capitalizeRole = (role: Role): string => labels[role];
