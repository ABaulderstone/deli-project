import {
  faArrowDown,
  faArrowUp,
  faTrash,
} from "@fortawesome/free-solid-svg-icons";
import type { UseFormReturn } from "react-hook-form";
import IconButton from "../../../../ui/components/IconButton/IconButton";
import type { ProductFormValues } from "../ProductForm/schema";
import VariantFields from "../VariantFields/VariantFields";

interface VariantRowProps {
  methods: UseFormReturn<ProductFormValues>;
  index: number;
  count: number;
  onMove: (from: number, to: number) => unknown;
  onRemove: (index: number) => unknown;
}

/** One variant when a product has several: its fields plus reorder and remove controls. */
export default function VariantRow({
  methods,
  index,
  count,
  onMove,
  onRemove,
}: VariantRowProps) {
  const number = index + 1;
  return (
    <fieldset className="border-line rounded-xl border p-4">
      {/* the legend names the group for assistive tech (it must be the first child); the
          visible heading sits in the flex row with the controls */}
      <legend className="sr-only">Variant {number}</legend>
      <div className="mb-2 flex items-center justify-between gap-2">
        <p aria-hidden="true" className="text-heading text-sm font-semibold">
          Variant {number}
        </p>
        <div className="flex gap-1">
          <IconButton
            icon={faArrowUp}
            label={`Move variant ${number} up`}
            disabled={index === 0}
            onClick={() => onMove(index, index - 1)}
          />
          <IconButton
            icon={faArrowDown}
            label={`Move variant ${number} down`}
            disabled={index === count - 1}
            onClick={() => onMove(index, index + 1)}
          />
          <IconButton
            icon={faTrash}
            label={`Remove variant ${number}`}
            variant="danger"
            // a product needs at least one variant
            disabled={count === 1}
            onClick={() => onRemove(index)}
          />
        </div>
      </div>
      <VariantFields methods={methods} prefix={`variants.${index}`} showLabel />
    </fieldset>
  );
}
