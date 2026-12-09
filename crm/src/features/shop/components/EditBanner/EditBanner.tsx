import { zodResolver } from "@hookform/resolvers/zod";
import { useState } from "react";
import { useForm, useWatch } from "react-hook-form";
import UnsavedChangesPrompt from "../../../../app/UnsavedChangesPrompt/UnsavedChangesPrompt";
import { useCategories } from "../../../categories/hooks/category-hooks";
import {
  applyBannerErrors,
  toBannerValues,
  toUpdateBannerRequest,
} from "../../api/banner-mappers";
import {
  useBannerProductOptions,
  useUpdateBanner,
} from "../../hooks/shop-hooks";
import type { BannerResponse } from "../../types";
import { SAVED_MESSAGE } from "../EditOpeningHours/EditOpeningHours";
import BannerForm from "../BannerForm/BannerForm";
import { bannerSchema, type BannerValues } from "../BannerForm/schema";

/**
 * The banner form wired to PUT /shop/banner. Mount it once the banner has loaded; it restarts from
 * what was saved. Products for the link picker load only once "A product" is chosen.
 */
export default function EditBanner({ banner }: { banner: BannerResponse }) {
  const update = useUpdateBanner();
  const categories = useCategories();
  const [saved, setSaved] = useState(() => toBannerValues(banner));
  const [status, setStatus] = useState<string>();
  const methods = useForm<BannerValues>({
    resolver: zodResolver(bannerSchema),
    defaultValues: saved,
  });
  const linkType = useWatch({ control: methods.control, name: "linkType" });
  const products = useBannerProductOptions(linkType === "PRODUCT");

  const onSubmit = (values: BannerValues) => {
    setStatus(undefined);
    update.mutate(toUpdateBannerRequest(values), {
      onSuccess: (response) => {
        const next = toBannerValues(response);
        setSaved(next);
        methods.reset(next);
        setStatus(SAVED_MESSAGE);
      },
      onError: (error) =>
        applyBannerErrors(methods.setError, error, values.linkType),
    });
  };

  return (
    <>
      <UnsavedChangesPrompt when={methods.formState.isDirty} />
      <BannerForm
        methods={methods}
        onSubmit={onSubmit}
        onReset={() => methods.reset(saved)}
        categories={categories.data ?? []}
        products={products.data}
        submitting={update.isPending}
        status={status}
      />
    </>
  );
}
