import type { ReactNode } from "react";

interface PageHeaderProps {
  title: string;
  description?: string;
  /** page-level actions, e.g. an "Add category" button */
  actions?: ReactNode;
}

/** The single h1 for a page, with optional description and actions aligned to the right. */
export default function PageHeader({
  title,
  description,
  actions,
}: PageHeaderProps) {
  return (
    <header className="mb-6 flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
      <div className="min-w-0">
        <h1 className="text-2xl font-semibold">{title}</h1>
        {description && <p className="mt-1 text-sm">{description}</p>}
      </div>
      {actions && <div className="flex shrink-0 gap-2">{actions}</div>}
    </header>
  );
}
