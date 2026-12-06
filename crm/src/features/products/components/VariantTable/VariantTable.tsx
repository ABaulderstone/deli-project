import {
  faArrowDown,
  faArrowUp,
  faPen,
  faTrash,
} from "@fortawesome/free-solid-svg-icons";
import { useLayoutEffect, useRef } from "react";
import Badge from "../../../../ui/components/Badge/Badge";
import IconButton from "../../../../ui/components/IconButton/IconButton";
import type { Variant } from "../../types";
import { marginPercent } from "../../utils/decimal";
import { formatSize } from "../../utils/units";

type Direction = "up" | "down";

interface VariantTableProps {
  /** in sort order */
  variants: Variant[];
  onEdit: (variant: Variant) => unknown;
  onDelete: (variant: Variant) => unknown;
  /** the full list of ids in the new order */
  onReorder: (variantIds: string[]) => unknown;
  /** a reorder is being saved: further moves are ignored until it settles */
  reordering?: boolean;
}

const NONE = "—";

/**
 * A product's variants with sizes, prices and margin (staff view), plus move, edit and delete
 * controls per row.
 */
export default function VariantTable({
  variants,
  onEdit,
  onDelete,
  onReorder,
  reordering = false,
}: VariantTableProps) {
  const buttons = useRef(new Map<string, HTMLButtonElement>());
  // after a move, keep focus on the moved row's button; if it just became disabled (the row
  // reached the top or bottom), use the opposite one, so focus never falls back to the page
  const refocus = useRef<{ id: string; dir: Direction } | null>(null);

  // runs when the rows come back in their new order (the reorder updates them optimistically)
  useLayoutEffect(() => {
    const target = refocus.current;
    if (!target) return;
    refocus.current = null;
    const same = buttons.current.get(`${target.id}-${target.dir}`);
    const opposite = buttons.current.get(
      `${target.id}-${target.dir === "up" ? "down" : "up"}`,
    );
    (same && !same.disabled ? same : opposite)?.focus();
  }, [variants]);

  const move = (index: number, dir: Direction) => {
    // aria-disabled rather than disabled while saving, so the focused button keeps focus
    if (reordering) return;
    const to = dir === "up" ? index - 1 : index + 1;
    const ids = variants.map((v) => v.id);
    [ids[index], ids[to]] = [ids[to], ids[index]];
    refocus.current = { id: variants[index].id, dir };
    onReorder(ids);
  };

  const register = (key: string) => (node: HTMLButtonElement | null) => {
    if (node) buttons.current.set(key, node);
    else buttons.current.delete(key);
  };

  return (
    <div className="border-line bg-surface overflow-x-auto rounded-xl border">
      <table className="w-full text-left text-sm">
        <thead className="border-line border-b text-xs">
          <tr>
            <th scope="col" className="px-4 py-2 font-medium">
              <span className="sr-only">Order</span>
            </th>
            <th scope="col" className="px-4 py-2 font-medium">
              Variant
            </th>
            <th scope="col" className="px-4 py-2 font-medium">
              Size
            </th>
            <th scope="col" className="px-4 py-2 font-medium">
              Price
            </th>
            <th scope="col" className="px-4 py-2 font-medium">
              Wholesale
            </th>
            <th scope="col" className="px-4 py-2 font-medium">
              Margin
            </th>
            <th scope="col" className="px-4 py-2 font-medium">
              <span className="sr-only">Actions</span>
            </th>
          </tr>
        </thead>
        <tbody className="divide-line divide-y">
          {variants.map((variant, index) => {
            const margin = marginPercent(variant.price, variant.wholesalePrice);
            return (
              <tr key={variant.id}>
                <td className="px-2 py-1 whitespace-nowrap">
                  <IconButton
                    ref={register(`${variant.id}-up`)}
                    icon={faArrowUp}
                    label={`Move ${variant.label} up`}
                    disabled={index === 0}
                    aria-disabled={reordering || undefined}
                    onClick={() => move(index, "up")}
                  />
                  <IconButton
                    ref={register(`${variant.id}-down`)}
                    icon={faArrowDown}
                    label={`Move ${variant.label} down`}
                    disabled={index === variants.length - 1}
                    aria-disabled={reordering || undefined}
                    onClick={() => move(index, "down")}
                  />
                </td>
                <th scope="row" className="text-heading px-4 py-2 font-medium">
                  <span className="flex flex-wrap items-center gap-2">
                    {variant.label}
                    {!variant.active && <Badge>Inactive</Badge>}
                  </span>
                </th>
                <td className="px-4 py-2">
                  {formatSize(variant.unitSize, variant.unitSizeUom) ?? NONE}
                </td>
                <td className="px-4 py-2 tabular-nums">
                  {variant.price ?? NONE}
                </td>
                <td className="px-4 py-2 tabular-nums">
                  {variant.wholesalePrice ?? NONE}
                </td>
                <td className="px-4 py-2 tabular-nums">
                  {margin === null ? NONE : `${margin}%`}
                </td>
                <td className="px-2 py-1 text-right whitespace-nowrap">
                  <IconButton
                    icon={faPen}
                    label={`Edit ${variant.label}`}
                    onClick={() => onEdit(variant)}
                  />
                  <IconButton
                    icon={faTrash}
                    label={`Delete ${variant.label}`}
                    variant="danger"
                    onClick={() => onDelete(variant)}
                  />
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
