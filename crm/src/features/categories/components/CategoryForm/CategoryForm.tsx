import { Controller, useWatch, type UseFormReturn } from "react-hook-form";
import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import FieldGroup from "../../../../ui/components/Form/FieldGroup/FieldGroup";
import Form from "../../../../ui/components/Form/Form";
import Input from "../../../../ui/components/Form/Input/Input";
import Switch from "../../../../ui/components/Switch/Switch";
import { slugHint, slugify } from "../../../../lib/slugify";
import type { CategoryFormValues } from "./schema";

interface CategoryFormProps {
  methods: UseFormReturn<CategoryFormValues>;
  onSubmit: (values: CategoryFormValues) => unknown;
  onCancel: () => unknown;
  /** create shows name + slug; edit adds sort order and active */
  mode: "create" | "edit";
  submitting?: boolean;
}

export default function CategoryForm({
  methods,
  onSubmit,
  onCancel,
  mode,
  submitting = false,
}: CategoryFormProps) {
  const {
    register,
    control,
    formState: { errors },
  } = methods;
  const [name, slug] = useWatch({ control, name: ["name", "slug"] });

  const generated = slugify(name ?? "");
  const hint = slugHint(name, slug, mode);

  return (
    <Form methods={methods} onSubmit={onSubmit}>
      {errors.root?.server && (
        <Alert variant="error">{errors.root.server.message}</Alert>
      )}
      <Input
        label="Name"
        data-autofocus
        error={errors.name?.message}
        {...register("name")}
      />
      <Input
        label="Slug"
        placeholder={generated || undefined}
        hint={hint}
        error={errors.slug?.message}
        {...register("slug")}
      />
      {mode === "edit" && (
        <FieldGroup direction="row">
          <Input
            label="Sort order"
            inputMode="numeric"
            hint="Lower numbers come first. Categories with the same number are sorted by name."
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
      )}
      <div className="flex justify-end gap-2">
        <Button variant="secondary" onClick={onCancel}>
          Cancel
        </Button>
        <Button type="submit" disabled={submitting}>
          {submitting ? "Saving…" : "Save"}
        </Button>
      </div>
    </Form>
  );
}
