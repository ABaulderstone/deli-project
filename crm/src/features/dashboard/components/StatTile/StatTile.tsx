import { useId } from "react";
import { Link } from "react-router";
import { textLinkClasses } from "../../../../ui/styles/link";

interface StatTileProps {
  /** what's counted, e.g. "Active products"; also names the tile for screen readers */
  label: string;
  value: number;
  /** a line under the number, e.g. "2 inactive" */
  detail?: string;
  /** where "View all" goes */
  to?: string;
  /** link text, e.g. "View products" */
  linkLabel?: string;
}

/** One headline number on the dashboard. */
export default function StatTile({
  label,
  value,
  detail,
  to,
  linkLabel,
}: StatTileProps) {
  const labelId = useId();
  return (
    <section
      aria-labelledby={labelId}
      className="border-line bg-surface flex flex-col gap-1 rounded-xl border p-4"
    >
      <h3 id={labelId} className="text-sm font-medium">
        {label}
      </h3>
      <p className="text-heading text-3xl font-semibold tabular-nums">
        {value}
      </p>
      {detail && <p className="text-xs">{detail}</p>}
      {to && linkLabel && (
        <Link to={to} className={`${textLinkClasses} mt-2 self-start`}>
          {linkLabel}
        </Link>
      )}
    </section>
  );
}
