import { useWatch, type UseFormReturn } from "react-hook-form";
import Input from "../../../../ui/components/Form/Input/Input";
import Select from "../../../../ui/components/Form/Select/Select";
import {
  marginPercent,
  normalizeMoney,
  wholesaleAtOrAboveRetail,
} from "../../utils/decimal";
import { UNIT_OPTIONS } from "../../utils/units";
import type { ProductFormValues } from "../ProductForm/schema";

interface VariantFieldsProps {
  methods: UseFormReturn<ProductFormValues>;
  index: number;
  /** a label input is only needed when the product has several variants */
  showLabel: boolean;
}

/**
 * The inputs for one variant: label (optional), size + unit, price and wholesale price. Used
 * inline when the product has a single variant, and inside each `VariantRow` otherwise, so both
 * write to the same `variants.N.*` paths and server errors land in the same place.
 */
export default function VariantFields({
  methods,
  index,
  showLabel,
}: VariantFieldsProps) {
  const {
    register,
    control,
    setValue,
    formState: { errors },
  } = methods;
  const rowErrors = errors.variants?.[index];
  const [price, wholesalePrice] = useWatch({
    control,
    name: [`variants.${index}.price`, `variants.${index}.wholesalePrice`],
  });

  // tidy "12.5" into "12.50" when leaving a money field (string-only, no float rounding)
  const moneyField = (field: "price" | "wholesalePrice") => {
    const registration = register(`variants.${index}.${field}`);
    return {
      ...registration,
      onBlur: (event: React.FocusEvent<HTMLInputElement>) => {
        const tidy = normalizeMoney(event.target.value);
        if (tidy !== event.target.value) {
          setValue(`variants.${index}.${field}`, tidy, { shouldDirty: true });
        }
        return registration.onBlur(event);
      },
    };
  };

  const margin = marginPercent(price, wholesalePrice);
  const atOrAbove = wholesaleAtOrAboveRetail(price, wholesalePrice);
  const wholesaleHint = atOrAbove
    ? `Wholesale is at or above retail${margin !== null ? ` (margin ${margin}%)` : ""}. You can still save.`
    : margin !== null
      ? `Margin ${margin}%`
      : "Staff only, never shown to customers.";

  return (
    <div className="flex flex-col gap-4">
      {showLabel && (
        <Input
          label="Label"
          placeholder="e.g. 200 g, Large, Whole wheel"
          error={rowErrors?.label?.message}
          {...register(`variants.${index}.label`)}
        />
      )}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Input
          label="Size"
          inputMode="decimal"
          autoComplete="off"
          hint="Optional, e.g. 250"
          error={rowErrors?.unitSize?.message}
          {...register(`variants.${index}.unitSize`)}
        />
        <Select
          label="Unit"
          error={rowErrors?.unitSizeUom?.message}
          {...register(`variants.${index}.unitSizeUom`)}
        >
          <option value="">No unit</option>
          {UNIT_OPTIONS.map((unit) => (
            <option key={unit.value} value={unit.value}>
              {unit.label}
            </option>
          ))}
        </Select>
        <Input
          label="Price"
          inputMode="decimal"
          autoComplete="off"
          hint="Optional"
          error={rowErrors?.price?.message}
          {...moneyField("price")}
        />
        <Input
          label="Wholesale price"
          inputMode="decimal"
          autoComplete="off"
          hint={wholesaleHint}
          error={rowErrors?.wholesalePrice?.message}
          {...moneyField("wholesalePrice")}
        />
      </div>
    </div>
  );
}
