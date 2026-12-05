import type { ReactNode } from "react";

type FieldGroupDirection = "row" | "column";

const directionClasses: Record<FieldGroupDirection, string> = {
  column: "flex-col",
  row: "flex-col sm:flex-row sm:*:flex-1",
};

interface FieldGroupProps {
  direction?: FieldGroupDirection;
  children: ReactNode;
}

export default function FieldGroup({
  direction = "column",
  children,
}: FieldGroupProps) {
  return (
    <div className={`flex gap-4 ${directionClasses[direction]}`}>
      {children}
    </div>
  );
}
