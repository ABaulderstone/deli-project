import { useEffect, useState } from "react";
import Button from "../../../../ui/components/Button/Button";
import Input from "../../../../ui/components/Form/Input/Input";
import MultiSelect from "../../../../ui/components/MultiSelect/MultiSelect";
import SegmentedControl from "../../../../ui/components/SegmentedControl/SegmentedControl";
import type { Category } from "../../../categories/types";
import {
  hasFilters,
  type ProductListParams,
  type ProductStatus,
} from "../../utils/list-params";

/** How long typing pauses before the search runs (and the URL changes). */
export const SEARCH_DEBOUNCE_MS = 300;

const STATUS_OPTIONS = [
  { value: "all", label: "All" },
  { value: "active", label: "Active" },
  { value: "inactive", label: "Inactive" },
] as const;

interface ProductFiltersProps {
  params: ProductListParams;
  categories: Category[];
  /** a debounced search; `replace` it in the URL so typing doesn't fill the history */
  onSearch: (q: string) => unknown;
  onCategoriesChange: (categoryIds: string[]) => unknown;
  onStatusChange: (status: ProductStatus) => unknown;
  onClear: () => unknown;
}

/**
 * The product list's search, category and status filters. Presentational: the values come from
 * the URL (via `params`) and changes go back to the page, which writes the URL. The only local
 * state is the search box's text between keystrokes and the debounced search.
 */
export default function ProductFilters({
  params,
  categories,
  onSearch,
  onCategoriesChange,
  onStatusChange,
  onClear,
}: ProductFiltersProps) {
  const [text, setText] = useState(params.q);
  // when the URL's q changes from outside (Clear filters, back/forward), show it in the box
  const [syncedQ, setSyncedQ] = useState(params.q);
  if (params.q !== syncedQ) {
    setSyncedQ(params.q);
    if (text.trim() !== params.q) setText(params.q);
  }

  useEffect(() => {
    if (text.trim() === params.q) return;
    const timer = setTimeout(() => onSearch(text.trim()), SEARCH_DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [text, params.q, onSearch]);

  return (
    <div
      role="search"
      aria-label="Filter products"
      className="mb-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-[minmax(0,2fr)_minmax(0,1fr)_auto_auto] lg:items-end"
    >
      <Input
        label="Search"
        type="search"
        placeholder="Name, slug or category"
        value={text}
        onChange={(event) => setText(event.target.value)}
        onKeyDown={(event) => {
          // run it now rather than after the pause
          if (event.key === "Enter" && text.trim() !== params.q) {
            onSearch(text.trim());
          }
        }}
        maxLength={100}
      />
      <MultiSelect
        label="Categories"
        options={categories.map((category) => ({
          value: category.id,
          label: category.name,
          hint: category.active ? undefined : "inactive",
        }))}
        selected={params.categoryIds}
        onChange={onCategoriesChange}
        placeholder="All categories"
        summary={(count) => `${count} categories`}
      />
      <SegmentedControl
        label="Status"
        options={STATUS_OPTIONS}
        value={params.status}
        onChange={onStatusChange}
      />
      <div>
        <Button
          variant="secondary"
          onClick={onClear}
          disabled={!hasFilters(params)}
        >
          Clear filters
        </Button>
      </div>
    </div>
  );
}
