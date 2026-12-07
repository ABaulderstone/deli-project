import {
  faChevronLeft,
  faChevronRight,
} from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import { Link } from "react-router";

interface PaginationProps {
  /** one-based */
  page: number;
  totalPages: number;
  /** the page "Previous" goes to, or null on the first page (e.g. the API's `previousPage`) */
  previousPage: number | null;
  /** the page "Next" goes to, or null on the last page (the API's `nextPage`) */
  nextPage: number | null;
  /** the link for a page, e.g. the current URL with `page` replaced */
  hrefFor: (page: number) => string;
  /** what's being paged, for the nav's name, e.g. "Products pages" */
  label?: string;
}

const linkClasses =
  "border-field-line bg-surface text-heading hover:bg-page focus-visible:ring-accent/40 inline-flex items-center gap-2 rounded-lg border px-3 py-1.5 text-sm font-medium focus-visible:ring-2 focus-visible:outline-none";
const disabledClasses =
  "border-line text-body/50 inline-flex cursor-not-allowed items-center gap-2 rounded-lg border px-3 py-1.5 text-sm font-medium";

/**
 * Previous / "Page 2 of 5" / Next, as real links, so the page lives in the URL (back works, and a
 * page can be opened in a new tab). At either end the link becomes plain text marked
 * `aria-disabled`. Renders nothing for a single page.
 */
export default function Pagination({
  page,
  totalPages,
  previousPage,
  nextPage,
  hrefFor,
  label = "Pagination",
}: PaginationProps) {
  if (totalPages <= 1) return null;

  return (
    <nav aria-label={label} className="flex items-center justify-between gap-3">
      {previousPage !== null ? (
        <Link to={hrefFor(previousPage)} className={linkClasses} rel="prev">
          <FontAwesomeIcon icon={faChevronLeft} aria-hidden="true" />
          Previous
        </Link>
      ) : (
        <span aria-disabled="true" className={disabledClasses}>
          <FontAwesomeIcon icon={faChevronLeft} aria-hidden="true" />
          Previous
        </span>
      )}
      <p className="text-sm tabular-nums">
        Page {page} of {totalPages}
      </p>
      {nextPage !== null ? (
        <Link to={hrefFor(nextPage)} className={linkClasses} rel="next">
          Next
          <FontAwesomeIcon icon={faChevronRight} aria-hidden="true" />
        </Link>
      ) : (
        <span aria-disabled="true" className={disabledClasses}>
          Next
          <FontAwesomeIcon icon={faChevronRight} aria-hidden="true" />
        </span>
      )}
    </nav>
  );
}
