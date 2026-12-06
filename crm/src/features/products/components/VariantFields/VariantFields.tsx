import {
  get,
  useWatch,
  type FieldError,
  type FieldValues,
  type Path,
  type PathValue,
  type UseFormReturn,
} from "react-hook-form";
import Input from "../../../../ui/components/Form/Input/Input";
import Select from "../../../../ui/components/Form/Select/Select";
import {
  marginPercent,
  normalizeMoney,
  wholesaleAtOrAboveRetail,
} from "../../utils/decimal";
import { UNIT_OPTIONS } from "../../utils/units";

type VariantField =
  "label" | "unitSize" | "unitSizeUom" | "price" | "wholesalePrice";

interface VariantFieldsProps<T extends FieldValues> {
  methods: UseFormReturn<T>;
  /**
   * Where the variant's values sit in the form: e.g. "variants.0" in the create form, or omitted
   * when they're the form's own top-level fields (the edit page's variant dialog).
   */
  prefix?: string;
  /** a label input is only needed when the product has several variants */
  showLabel: boolean;
  /** marks the label input `data-autofocus`, so a `Modal` focuses it when it opens */
  autoFocusLabel?: boolean;
}

/**
 * The inputs for one variant: label (optional), size + unit, price and wholesale price. Used
 * inline when the product has a single variant and inside each `VariantRow` otherwise (both
 * write to `variants.N.*`, so server errors land in the same place), and in the variant dialog.
 */
export default function VariantFields<T extends FieldValues>({
  methods,
  prefix,
  showLabel,
  autoFocusLabel = false,
}: VariantFieldsProps<T>) {
  const {
    register,
    control,
    setValue,
    formState: { errors },
  } = methods;
  const path = (field: VariantField) =>
    (prefix ? `${prefix}.${field}` : field) as Path<T>;
  const errorFor = (field: VariantField) =>
    (get(errors, path(field)) as FieldError | undefined)?.message;
  const [price, wholesalePrice] = useWatch({
    control,
    name: [path("price"), path("wholesalePrice")],
  }) as [string | undefined, string | undefined];

  // tidy "12.5" into "12.50" when leaving a money field (string-only, no float rounding)
  const moneyField = (field: "price" | "wholesalePrice") => {
    const registration = register(path(field));
    return {
      ...registration,
      onBlur: (event: React.FocusEvent<HTMLInputElement>) => {
        const tidy = normalizeMoney(event.target.value);
        if (tidy !== event.target.value) {
          setValue(path(field), tidy as PathValue<T, Path<T>>, {
            shouldDirty: true,
          });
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
    // sized by its own width, not the window's: it sits in the wide create form and in a dialog
    <div className="@container flex flex-col gap-4">
      {showLabel && (
        <Input
          label="Label"
          placeholder="e.g. 200 g, Large, Whole wheel"
          data-autofocus={autoFocusLabel || undefined}
          error={errorFor("label")}
          {...register(path("label"))}
        />
      )}
      <div className="grid grid-cols-1 gap-4 @md:grid-cols-2 @2xl:grid-cols-4">
        <Input
          label="Size"
          inputMode="decimal"
          autoComplete="off"
          hint="Optional, e.g. 250"
          error={errorFor("unitSize")}
          {...register(path("unitSize"))}
        />
        <Select
          label="Unit"
          error={errorFor("unitSizeUom")}
          {...register(path("unitSizeUom"))}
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
          error={errorFor("price")}
          {...moneyField("price")}
        />
        <Input
          label="Wholesale price"
          inputMode="decimal"
          autoComplete="off"
          hint={wholesaleHint}
          error={errorFor("wholesalePrice")}
          {...moneyField("wholesalePrice")}
        />
      </div>
    </div>
  );
}
