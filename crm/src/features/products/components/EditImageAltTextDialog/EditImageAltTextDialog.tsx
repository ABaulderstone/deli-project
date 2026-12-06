import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { applyServerErrors } from "../../../../lib/form-errors";
import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import Form from "../../../../ui/components/Form/Form";
import Input from "../../../../ui/components/Form/Input/Input";
import { useUpdateImageAltText } from "../../hooks/product-hooks";
import type { Product } from "../../types";
import {
  ALT_TEXT_FIELDS,
  ALT_TEXT_HINT,
  altTextDefaults,
  altTextSchema,
  type AltTextValues,
} from "./schema";

interface EditImageAltTextDialogProps {
  product: Product;
  onDone: () => unknown;
}

/** Modal content: PATCH /products/{id}/image. Blank clears it (the product name is used). */
export default function EditImageAltTextDialog({
  product,
  onDone,
}: EditImageAltTextDialogProps) {
  const update = useUpdateImageAltText(product.id);
  const methods = useForm<AltTextValues>({
    resolver: zodResolver(altTextSchema),
    defaultValues: altTextDefaults(product.image?.altText ?? null),
  });
  const { errors } = methods.formState;

  const onSubmit = ({ altText }: AltTextValues) =>
    update.mutate(altText, {
      onSuccess: () => onDone(),
      onError: (error) =>
        applyServerErrors(methods.setError, error, ALT_TEXT_FIELDS),
    });

  return (
    <Form methods={methods} onSubmit={onSubmit}>
      {errors.root?.server && (
        <Alert variant="error">{errors.root.server.message}</Alert>
      )}
      <Input
        label="Alt text"
        hint={ALT_TEXT_HINT}
        error={errors.altText?.message}
        data-autofocus
        {...methods.register("altText")}
      />
      <div className="flex justify-end gap-2">
        <Button variant="secondary" onClick={onDone}>
          Cancel
        </Button>
        <Button type="submit" disabled={update.isPending}>
          {update.isPending ? "Saving…" : "Save"}
        </Button>
      </div>
    </Form>
  );
}
