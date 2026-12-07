import { faCircleCheck } from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import { useId } from "react";
import { Link } from "react-router";
import Badge from "../../../../ui/components/Badge/Badge";
import { textLinkClasses } from "../../../../ui/styles/link";
import type { Attention } from "../../types";

interface AttentionCardProps {
  /** the gap, e.g. "No image" */
  title: string;
  /** shown when nothing has the gap, e.g. "Every active product has an image." */
  allClearText: string;
  /** why it matters, shown under the title */
  hint?: string;
  attention: Attention;
}

/**
 * One kind of gap in the active catalogue: the count, the first products by name (each links to
 * its edit page) and "and N more" when the API named only some of them.
 */
export default function AttentionCard({
  title,
  allClearText,
  hint,
  attention,
}: AttentionCardProps) {
  const titleId = useId();
  const more = attention.count - attention.products.length;

  return (
    <section
      aria-labelledby={titleId}
      className="border-line bg-surface flex flex-col gap-3 rounded-xl border p-4"
    >
      <div>
        <div className="flex items-center justify-between gap-2">
          <h3 id={titleId} className="text-heading font-medium">
            {title}
          </h3>
          {attention.count > 0 ? (
            <Badge variant="warning">{attention.count} to check</Badge>
          ) : (
            <Badge variant="success">All set</Badge>
          )}
        </div>
        {hint && <p className="mt-1 text-xs">{hint}</p>}
      </div>

      {attention.count === 0 ? (
        <p className="flex items-center gap-2 text-sm">
          <FontAwesomeIcon
            icon={faCircleCheck}
            className="text-emerald-600"
            aria-hidden="true"
          />
          {allClearText}
        </p>
      ) : (
        <>
          <ul aria-labelledby={titleId} className="flex flex-col gap-1">
            {attention.products.map((product) => (
              <li key={product.id} className="truncate">
                <Link
                  to={`/products/${product.id}`}
                  className={textLinkClasses}
                >
                  {product.name}
                </Link>
              </li>
            ))}
          </ul>
          {more > 0 && (
            <p className="text-sm">
              …and {more} more.{" "}
              <Link to="/products" className={textLinkClasses}>
                See all products
              </Link>
            </p>
          )}
        </>
      )}
    </section>
  );
}
