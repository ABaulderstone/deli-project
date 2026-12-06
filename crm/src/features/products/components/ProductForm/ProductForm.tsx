import { faPlus, faRotateLeft } from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import { useState, type KeyboardEvent } from "react";
import {
  Controller,
  useFieldArray,
  useWatch,
  type UseFormReturn,
} from "react-hook-form";
import { slugify } from "../../../../lib/slugify";
import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import Form from "../../../../ui/components/Form/Form";
import Input from "../../../../ui/components/Form/Input/Input";
import Select from "../../../../ui/components/Form/Select/Select";
import TextArea from "../../../../ui/components/Form/TextArea/TextArea";
import Switch from "../../../../ui/components/Switch/Switch";
import type { Category } from "../../../categories/types";
import VariantFields from "../VariantFields/VariantFields";
import VariantRow from "../VariantRow/VariantRow";
import {
  emptyVariant,
  MAX_VARIANTS,
  type ProductFormValues,
  type VariantFormValues,
} from "./schema";

interface ProductFormProps {
  methods: UseFormReturn<ProductFormValues>;
  /** for the category select, in the backend's order; inactive ones are labelled */
  categories: Category[];
  onSubmit: (values: ProductFormValues) => unknown;
  onCancel: () => unknown;
  submitting?: boolean;
}

interface Removed {
  index: number;
  values: VariantFormValues;
}

/**
 * Create-product form: product details plus its variants. Presentational: the page owns
 * `useForm` and the mutation.
 *
 * With "Comes in more than one size" off, the single variant's fields are shown as if they were
 * the product's own (and it's sent labelled "Standard"). On, each variant is a row with a label
 * and reorder/remove controls. Both modes edit `variants.N.*`, so server errors map the same way.
 */
export default function ProductForm({
  methods,
  categories,
  onSubmit,
  onCancel,
  submitting = false,
}: ProductFormProps) {
  const {
    register,
    control,
    getValues,
    formState: { errors, submitCount },
  } = methods;
  const { fields, append, remove, insert, move } = useFieldArray({
    control,
    name: "variants",
  });
  const [name, slug, hasVariants] = useWatch({
    control,
    name: ["name", "slug", "hasVariants"],
  });
  // the last removed row, so it can be put back (instead of confirming every removal)
  const [removed, setRemoved] = useState<Removed | null>(null);

  const generated = slugify(name ?? "");
  const slugHint = slug?.trim()
    ? "Lower-case letters, numbers and hyphens. Must be unique."
    : generated
      ? `Will be "${generated}" (a number is added if it's taken).`
      : "Leave blank to generate it from the name.";

  const removeVariant = (index: number) => {
    setRemoved({ index, values: getValues(`variants.${index}`) });
    remove(index);
  };
  const undoRemove = () => {
    if (!removed) return;
    insert(Math.min(removed.index, fields.length), removed.values);
    setRemoved(null);
  };
  const addVariant = () => {
    setRemoved(null);
    // focuses the new row's first field (its label)
    append(emptyVariant, { focusName: `variants.${fields.length}.label` });
  };

  // Enter in a variant field would submit the whole form mid-entry; only the Save button should
  const keepEnterInRows = (event: KeyboardEvent<HTMLDivElement>) => {
    if (event.key === "Enter" && event.target instanceof HTMLInputElement) {
      event.preventDefault();
    }
  };

  const variantsError =
    errors.variants?.message ?? errors.variants?.root?.message;
  // in single mode the label is hidden, so an error on it (unlikely: it's sent as "Standard")
  // would otherwise be invisible
  const hiddenLabelError = !hasVariants && errors.variants?.[0]?.label?.message;
  const hasErrors = Object.keys(errors).length > 0;

  return (
    <Form methods={methods} onSubmit={onSubmit}>
      {errors.root?.server && (
        <Alert variant="error">{errors.root.server.message}</Alert>
      )}
      {submitCount > 0 && hasErrors && !errors.root?.server && (
        <Alert variant="error">
          Some fields need attention. They're marked below.
        </Alert>
      )}

      <section
        aria-labelledby="product-details"
        className="flex flex-col gap-4"
      >
        <h2 id="product-details" className="text-lg font-semibold">
          Details
        </h2>
        <Input
          label="Name"
          data-autofocus
          error={errors.name?.message}
          {...register("name")}
        />
        <Input
          label="Slug"
          placeholder={generated || undefined}
          hint={slugHint}
          error={errors.slug?.message}
          {...register("slug")}
        />
        <Select
          label="Category"
          error={errors.categoryId?.message}
          {...register("categoryId")}
        >
          <option value="">Choose a category</option>
          {categories.map((category) => (
            <option key={category.id} value={category.id}>
              {category.active ? category.name : `${category.name} (inactive)`}
            </option>
          ))}
        </Select>
        <TextArea
          label="Description"
          error={errors.description?.message}
          {...register("description")}
        />
      </section>

      <section
        aria-labelledby="product-variants"
        className="flex flex-col gap-4"
      >
        <h2 id="product-variants" className="text-lg font-semibold">
          Sizes and prices
        </h2>
        <div className="flex flex-col gap-1">
          <Controller
            control={control}
            name="hasVariants"
            render={({ field }) => (
              <Switch
                label="Comes in more than one size"
                checked={field.value}
                onChange={field.onChange}
                // turning it off would silently drop every variant but the first
                disabled={field.value && fields.length > 1}
              />
            )}
          />
          <p className="text-xs">
            {hasVariants && fields.length > 1
              ? "Remove the extra variants to switch back to a single size."
              : hasVariants
                ? "Give each variant a label, e.g. 200 g or Whole wheel."
                : 'Saved as one variant called "Standard".'}
          </p>
        </div>

        {variantsError && <Alert variant="error">{variantsError}</Alert>}
        {hiddenLabelError && (
          <Alert variant="error">Variant label: {hiddenLabelError}</Alert>
        )}

        {hasVariants ? (
          <div className="flex flex-col gap-3" onKeyDown={keepEnterInRows}>
            {fields.map((field, index) => (
              <VariantRow
                key={field.id}
                methods={methods}
                index={index}
                count={fields.length}
                onMove={(from, to) => {
                  setRemoved(null);
                  move(from, to);
                }}
                onRemove={removeVariant}
              />
            ))}
            {removed && (
              <div
                role="status"
                className="flex flex-wrap items-center gap-3 text-sm"
              >
                <span>
                  Removed{" "}
                  {removed.values.label.trim()
                    ? `"${removed.values.label.trim()}"`
                    : `variant ${removed.index + 1}`}
                  .
                </span>
                <Button variant="secondary" onClick={undoRemove}>
                  <FontAwesomeIcon icon={faRotateLeft} className="mr-2" />
                  Undo
                </Button>
              </div>
            )}
            <div>
              <Button
                variant="secondary"
                onClick={addVariant}
                disabled={fields.length >= MAX_VARIANTS}
              >
                <FontAwesomeIcon icon={faPlus} className="mr-2" />
                Add variant
              </Button>
            </div>
          </div>
        ) : (
          <div onKeyDown={keepEnterInRows}>
            <VariantFields methods={methods} index={0} showLabel={false} />
          </div>
        )}
      </section>

      <div className="flex justify-end gap-2">
        <Button variant="secondary" onClick={onCancel}>
          Cancel
        </Button>
        <Button type="submit" disabled={submitting}>
          {submitting ? "Saving…" : "Save product"}
        </Button>
      </div>
    </Form>
  );
}
