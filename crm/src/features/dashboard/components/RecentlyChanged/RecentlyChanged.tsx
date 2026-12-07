import { Link } from "react-router";
import Badge from "../../../../ui/components/Badge/Badge";
import { formatDateTime } from "../../../../lib/format-date";
import type { RecentProduct } from "../../types";

interface RecentlyChangedProps {
  /** newest first */
  products: RecentProduct[];
  /** the heading's id, which names the list */
  labelledBy: string;
}

/** The products changed most recently (the product itself, a variant or its image). */
export default function RecentlyChanged({
  products,
  labelledBy,
}: RecentlyChangedProps) {
  return (
    <ol
      aria-labelledby={labelledBy}
      className="border-line bg-surface divide-line divide-y rounded-xl border"
    >
      {products.map((product) => (
        <li
          key={product.id}
          className="flex flex-wrap items-center gap-x-4 gap-y-1 px-4 py-3"
        >
          <Link
            to={`/products/${product.id}`}
            className="text-heading focus-visible:ring-accent/40 min-w-0 flex-1 truncate rounded font-medium underline-offset-4 hover:underline focus-visible:ring-2 focus-visible:outline-none"
          >
            {product.name}
          </Link>
          {!product.active && <Badge>Inactive</Badge>}
          <time dateTime={product.updatedAt} className="text-xs tabular-nums">
            {formatDateTime(product.updatedAt)}
          </time>
        </li>
      ))}
    </ol>
  );
}
