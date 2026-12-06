import { zodResolver } from "@hookform/resolvers/zod";
import { useEffect, useRef, useState, type ChangeEvent } from "react";
import { useForm } from "react-hook-form";
import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import Form from "../../../../ui/components/Form/Form";
import Input from "../../../../ui/components/Form/Input/Input";
import { useUploadProductImage } from "../../hooks/product-hooks";
import type { Product } from "../../types";
import {
  ACCEPTED_IMAGE_TYPES,
  checkImageFile,
  formatBytes,
  imageErrorMessage,
  MAX_IMAGE_BYTES,
} from "../../utils/images";
import {
  ALT_TEXT_HINT,
  altTextDefaults,
  altTextSchema,
  type AltTextValues,
} from "../EditImageAltTextDialog/schema";

interface UploadImageDialogProps {
  product: Product;
  onDone: () => unknown;
}

const PHASE_STATUS = {
  idle: "",
  uploading: "Uploading the image…",
  processing:
    "Processing: turning it the right way up, removing location data and resizing…",
} as const;

/**
 * Modal content: choose a file, see a preview, optionally describe it, then upload. The file goes
 * straight to Blob Storage, and the API then processes it (see `useUploadProductImage`). Replacing
 * starts with blank alt text, because it's a different photo.
 */
export default function UploadImageDialog({
  product,
  onDone,
}: UploadImageDialogProps) {
  const { mutation: upload, phase } = useUploadProductImage(product.id);
  const [file, setFile] = useState<File | null>(null);
  const [preview, setPreview] = useState<string | null>(null);
  const [fileError, setFileError] = useState<string>();
  const methods = useForm<AltTextValues>({
    resolver: zodResolver(altTextSchema),
    defaultValues: altTextDefaults(null),
  });

  // the preview is an object URL (the file never leaves the browser for it); free it when done
  const previewRef = useRef<string | null>(null);
  const releasePreview = () => {
    if (previewRef.current) URL.revokeObjectURL(previewRef.current);
    previewRef.current = null;
  };
  useEffect(() => releasePreview, []);

  const choose = (event: ChangeEvent<HTMLInputElement>) => {
    const chosen = event.target.files?.[0] ?? null;
    releasePreview();
    upload.reset();
    const problem = chosen ? checkImageFile(chosen) : null;
    setFileError(problem ?? undefined);
    if (!chosen || problem) {
      setFile(null);
      setPreview(null);
      return;
    }
    previewRef.current = URL.createObjectURL(chosen);
    setFile(chosen);
    setPreview(previewRef.current);
  };

  const onSubmit = ({ altText }: AltTextValues) => {
    if (!file) {
      setFileError("Choose an image to upload.");
      return;
    }
    upload.mutate({ file, altText }, { onSuccess: () => onDone() });
  };

  const busy = upload.isPending;
  const submitLabel =
    phase === "uploading"
      ? "Uploading…"
      : phase === "processing"
        ? "Processing…"
        : product.image
          ? "Replace image"
          : "Upload image";

  return (
    <Form methods={methods} onSubmit={onSubmit}>
      {upload.isError && (
        <Alert variant="error" title="Couldn't upload the image">
          {imageErrorMessage(upload.error)}
        </Alert>
      )}
      <Input
        type="file"
        label="Image file"
        accept={ACCEPTED_IMAGE_TYPES.join(",")}
        hint={`JPEG, PNG or WebP, up to ${formatBytes(MAX_IMAGE_BYTES)}. Large photos are resized, turned the right way up and have their location data removed.`}
        error={fileError}
        onChange={choose}
        disabled={busy}
        data-autofocus
      />
      {file && preview && (
        <figure className="flex flex-col gap-2">
          <img
            src={preview}
            alt="Preview of the chosen image"
            className="border-line bg-page max-h-64 w-full rounded-lg border object-contain"
          />
          <figcaption className="text-xs">
            {file.name} · {formatBytes(file.size)}
          </figcaption>
        </figure>
      )}
      <Input
        label="Alt text (optional)"
        hint={ALT_TEXT_HINT}
        error={methods.formState.errors.altText?.message}
        disabled={busy}
        {...methods.register("altText")}
      />
      <p role="status" className="text-sm">
        {PHASE_STATUS[phase]}
      </p>
      <div className="flex justify-end gap-2">
        <Button variant="secondary" onClick={onDone} disabled={busy}>
          Cancel
        </Button>
        <Button type="submit" disabled={busy}>
          {submitLabel}
        </Button>
      </div>
    </Form>
  );
}
