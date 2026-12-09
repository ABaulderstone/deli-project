import { Controller, type UseFormReturn } from "react-hook-form";
import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import Form from "../../../../ui/components/Form/Form";
import Input from "../../../../ui/components/Form/Input/Input";
import Select from "../../../../ui/components/Form/Select/Select";
import Switch from "../../../../ui/components/Switch/Switch";
import { MAX_BANNER_TEXT, type BannerValues } from "./schema";

export interface LinkOption {
  id: string;
  name: string;
}

interface BannerFormProps {
  methods: UseFormReturn<BannerValues>;
  onSubmit: (values: BannerValues) => unknown;
  onReset: () => unknown;
  categories: (LinkOption & { active: boolean })[];
  /** undefined while loading (only fetched once "A product" is chosen) */
  products: LinkOption[] | undefined;
  submitting?: boolean;
  /** "Changes saved." after a save; announced, since the region is always mounted */
  status?: string;
}

/**
 * The website banner: on/off, its text (with a preview), an optional link and optional start and
 * end. Presentational: the container supplies the categories and products to link to.
 */
export default function BannerForm({
  methods,
  onSubmit,
  onReset,
  categories,
  products,
  submitting = false,
  status,
}: BannerFormProps) {
  const {
    register,
    control,
    watch,
    formState: { errors, isDirty },
  } = methods;
  const text = watch("text");
  const linkType = watch("linkType");
  const length = text.trim().length;

  return (
    <Form methods={methods} onSubmit={onSubmit}>
      {errors.root?.server && (
        <Alert variant="error">{errors.root.server.message}</Alert>
      )}
      <Controller
        control={control}
        name="enabled"
        render={({ field }) => (
          <Switch
            label="Show the banner on the website"
            checked={field.value}
            onChange={field.onChange}
          />
        )}
      />
      <Input
        label="Text"
        hint={`${length} of ${MAX_BANNER_TEXT} characters. Plain text, e.g. "Extended Christmas hours".`}
        error={errors.text?.message}
        {...register("text")}
      />
      {length > 0 && (
        <figure className="flex flex-col gap-1.5">
          <figcaption className="text-heading text-sm font-medium">
            Preview
          </figcaption>
          <p className="bg-accent rounded-lg px-4 py-2 text-center text-sm font-medium text-white">
            {text.trim()}
          </p>
        </figure>
      )}
      <div className="grid gap-4 sm:grid-cols-2">
        <Select label="Links to" {...register("linkType")}>
          <option value="">Nothing</option>
          <option value="HOURS">Opening hours</option>
          <option value="CATEGORY">A category</option>
          <option value="PRODUCT">A product</option>
        </Select>
        {linkType === "CATEGORY" && (
          <Select
            label="Category"
            error={errors.categoryId?.message}
            {...register("categoryId")}
          >
            <option value="">Choose a category</option>
            {categories.map((category) => (
              <option key={category.id} value={category.id}>
                {category.active
                  ? category.name
                  : `${category.name} (inactive, so not linked)`}
              </option>
            ))}
          </Select>
        )}
        {linkType === "PRODUCT" && (
          <Select
            label="Product"
            error={errors.productId?.message}
            disabled={!products}
            {...register("productId")}
          >
            <option value="">
              {products ? "Choose a product" : "Loading products…"}
            </option>
            {products?.map((product) => (
              <option key={product.id} value={product.id}>
                {product.name}
              </option>
            ))}
          </Select>
        )}
      </div>
      <fieldset className="flex flex-col gap-3">
        <legend className="text-heading mb-1 text-sm font-semibold">
          Dates (optional)
        </legend>
        <p className="text-xs">
          Leave them empty to show the banner until you switch it off. With an
          end, it disappears from the website at that time by itself.
        </p>
        <div className="grid gap-4 sm:grid-cols-2">
          <Input
            type="datetime-local"
            label="Starts"
            error={errors.startsAt?.message}
            {...register("startsAt")}
          />
          <Input
            type="datetime-local"
            label="Ends"
            error={errors.endsAt?.message}
            {...register("endsAt")}
          />
        </div>
      </fieldset>
      <div className="flex flex-wrap items-center justify-end gap-3">
        <p role="status" className="mr-auto text-sm">
          {status}
        </p>
        <Button
          variant="secondary"
          onClick={onReset}
          disabled={!isDirty || submitting}
        >
          Undo changes
        </Button>
        <Button type="submit" disabled={!isDirty || submitting}>
          {submitting ? "Saving…" : "Save"}
        </Button>
      </div>
    </Form>
  );
}
