import { Controller, type UseFormReturn } from "react-hook-form";
import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import Form from "../../../../ui/components/Form/Form";
import Switch from "../../../../ui/components/Switch/Switch";
import VariantFields from "../VariantFields/VariantFields";
import type { VariantDialogValues } from "./schema";

interface VariantFormProps {
  methods: UseFormReturn<VariantDialogValues>;
  onSubmit: (values: VariantDialogValues) => unknown;
  onCancel: () => unknown;
  /** add: new variants start active, so there's no switch; edit: shows the Active switch */
  mode: "add" | "edit";
  /**
   * The variant is the product's only active one, so it can't be switched off (the API refuses
   * it). Only used in edit mode.
   */
  lastActive?: boolean;
  submitting?: boolean;
}

/** A single variant's fields in a dialog. Presentational: the dialog container saves. */
export default function VariantForm({
  methods,
  onSubmit,
  onCancel,
  mode,
  lastActive = false,
  submitting = false,
}: VariantFormProps) {
  const {
    control,
    formState: { errors },
  } = methods;

  return (
    <Form methods={methods} onSubmit={onSubmit}>
      {errors.root?.server && (
        <Alert variant="error">{errors.root.server.message}</Alert>
      )}
      {/* a short form: Enter in a field saves it */}
      <VariantFields methods={methods} showLabel autoFocusLabel />
      {mode === "edit" && (
        <div className="flex flex-col gap-1">
          <Controller
            control={control}
            name="active"
            render={({ field }) => (
              <Switch
                label="Active"
                checked={field.value}
                onChange={field.onChange}
                disabled={lastActive && field.value}
              />
            )}
          />
          <p className="text-xs">
            {lastActive
              ? "This is the only active variant. Activate another one before switching this off."
              : "Inactive variants stay in the CRM but aren't offered on the storefront."}
          </p>
        </div>
      )}
      <div className="flex justify-end gap-2">
        <Button variant="secondary" onClick={onCancel}>
          Cancel
        </Button>
        <Button type="submit" disabled={submitting}>
          {submitting ? "Saving…" : mode === "add" ? "Add variant" : "Save"}
        </Button>
      </div>
    </Form>
  );
}
