import type { ReactNode } from "react";

type BadgeVariant = "success" | "warning" | "neutral";

const variantClasses: Record<BadgeVariant, string> = {
  success: "border-emerald-200 bg-emerald-50 text-emerald-800",
  warning: "border-amber-200 bg-amber-50 text-amber-900",
  neutral: "border-line bg-page text-body",
};

interface BadgeProps {
  variant?: BadgeVariant;
  children: ReactNode;
}

/** A small status label (e.g. Active / Inactive). Text carries the meaning, not just colour. */
export default function Badge({ variant = "neutral", children }: BadgeProps) {
  return (
    <span
      className={`inline-flex items-center rounded-full border px-2 py-0.5 text-xs font-medium ${variantClasses[variant]}`}
    >
      {children}
    </span>
  );
}
