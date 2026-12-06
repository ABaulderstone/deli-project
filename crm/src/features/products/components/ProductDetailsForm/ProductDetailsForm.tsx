import { Controller, useWatch, type UseFormReturn } from "react-hook-form";
import { slugHint, slugify } from "../../../../lib/slugify";
import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import FieldGroup from "../../../../ui/components/Form/FieldGroup/FieldGroup";
import Form from "../../../../ui/components/Form/Form";
import Input from "../../../../ui/components/Form/Input/Input";
import Select from "../../../../ui/components/Form/Select/Select";
import TextArea from "../../../../ui/components/Form/TextArea/TextArea";
import Switch from "../../../../ui/components/Switch/Switch";
import type { Category } from "../../../categories/types";
import type { ProductDetailsValues } from "./schema";

interface ProductDetailsFormProps {
  methods: UseFormReturn<ProductDetailsValues>;
  /** for the category select, in the backend's order; inactive ones are labelled */
  categories: Category[];
  onSubmit: (values: ProductDetailsValues) => unknown;
  /** puts the form back to the last saved values */
  onReset: () => unknown;
  submitting?: boolean;
  /** shown next to the buttons after a save, e.g. "Saved" */
  status?: string;
}

/** The edit page's product details (not its variants). Presentational: the container saves. */
export default function ProductDetailsForm({
  methods,
  categories,
  onSubmit,
  onReset,
  submitting = false,
  status,
}: ProductDetailsFormProps) {
  const {
    register,
    control,
    formState: { errors, isDirty },
  } = methods;
  const [name, slug] = useWatch({ control, name: ["name", "slug"] });
  const generated = slugify(name ?? "");

  return (
    <Form methods={methods} onSubmit={onSubmit}>
      {errors.root?.server && (
        <Alert variant="error">{errors.root.server.message}</Alert>
      )}
      <Input label="Name" error={errors.name?.message} {...register("name")} />
      <Input
        label="Slug"
        placeholder={generated || undefined}
        hint={slugHint(name, slug, "edit")}
        error={errors.slug?.message}
        {...register("slug")}
      />
      <Select
        label="Category"
        error={errors.categoryId?.message}
        {...register("categoryId")}
      >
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
      <FieldGroup direction="row">
        <Input
          label="Sort order"
          inputMode="numeric"
          hint="Lower numbers come first. Products with the same number are sorted by name."
          error={errors.sortOrder?.message}
          {...register("sortOrder")}
        />
        <Controller
          control={control}
          name="active"
          render={({ field }) => (
            <Switch
              label="Active"
              variant="stacked"
              checked={field.value}
              onChange={field.onChange}
            />
          )}
        />
      </FieldGroup>
      <div className="flex flex-wrap items-center justify-end gap-2">
        {/* always mounted: a live region added together with its text may not be announced */}
        <p role="status" className="mr-auto text-sm">
          {status && !isDirty ? status : ""}
        </p>
        <Button
          variant="secondary"
          onClick={onReset}
          disabled={!isDirty || submitting}
        >
          Undo changes
        </Button>
        <Button type="submit" disabled={!isDirty || submitting}>
          {submitting ? "Saving…" : "Save changes"}
        </Button>
      </div>
    </Form>
  );
}
