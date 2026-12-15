import {
  keepPreviousData,
  useMutation,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query";
import { useState } from "react";
import {
  addVariant,
  createProduct,
  deleteProduct,
  deleteVariant,
  getProduct,
  getProducts,
  reorderVariants,
  updateProduct,
  updateVariant,
} from "../api/product-api";
import {
  attachImage,
  createImageUpload,
  deleteImage,
  updateImageAltText,
  uploadToBlobStorage,
} from "../api/product-image-api";
import type {
  CreateVariantRequest,
  Product,
  UpdateProductRequest,
  UpdateVariantRequest,
} from "../types";
import type { ProductListParams } from "../utils/list-params";
import { expectSiteBuild } from "../../site-build/hooks/query-keys";
import { PRODUCT_LISTS_KEY, productKey, productListKey } from "./query-keys";

/**
 * One page of the list. While a new page or filter loads, the previous result stays on screen
 * (`keepPreviousData`, with `isPlaceholderData` true) instead of flashing a spinner.
 */
export function useProducts(params: ProductListParams) {
  return useQuery({
    queryKey: productListKey(params),
    queryFn: () => getProducts(params),
    placeholderData: keepPreviousData,
  });
}

export function useProduct(id: string) {
  return useQuery({ queryKey: productKey(id), queryFn: () => getProduct(id) });
}

/**
 * The list shows names, thumbnails, statuses and variant counts, and a write can move a product
 * between pages or filters, so every product write refetches every cached page of it. Every
 * product write also starts a website build (the API asks for one), which Site details follows.
 */
const invalidateList = (queryClient: ReturnType<typeof useQueryClient>) => {
  expectSiteBuild(queryClient);
  return queryClient.invalidateQueries({ queryKey: PRODUCT_LISTS_KEY });
};

/**
 * Seeds the new product's detail query with the response (the page goes there next, so it shows
 * without a second request) and refetches the list, whose order the server owns.
 */
export function useCreateProduct() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: createProduct,
    onSuccess: (product) => {
      queryClient.setQueryData(productKey(product.id), product);
      return invalidateList(queryClient);
    },
  });
}

/** The PATCH returns the whole product, so the detail query takes it as is. */
export function useUpdateProduct(id: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (request: UpdateProductRequest) => updateProduct(id, request),
    onSuccess: (product) => {
      queryClient.setQueryData(productKey(id), product);
      return invalidateList(queryClient);
    },
  });
}

/**
 * The page navigates away on success. The detail query is left in the cache (not removed) so the
 * still-mounted page doesn't refetch it and flash "Product not found" on the way out.
 */
export function useDeleteProduct(id: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => deleteProduct(id),
    onSuccess: () => invalidateList(queryClient),
  });
}

/** Variant writes return only the variant: refetch the product (and the list's counts). */
function useInvalidateProduct(productId: string) {
  const queryClient = useQueryClient();
  return () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: productKey(productId) }),
      invalidateList(queryClient),
    ]);
}

export function useAddVariant(productId: string) {
  const invalidate = useInvalidateProduct(productId);
  return useMutation({
    mutationFn: (request: CreateVariantRequest) =>
      addVariant(productId, request),
    onSuccess: invalidate,
  });
}

export function useUpdateVariant(productId: string) {
  const invalidate = useInvalidateProduct(productId);
  return useMutation({
    mutationFn: ({
      variantId,
      request,
    }: {
      variantId: string;
      request: UpdateVariantRequest;
    }) => updateVariant(productId, variantId, request),
    onSuccess: invalidate,
  });
}

export function useDeleteVariant(productId: string) {
  const invalidate = useInvalidateProduct(productId);
  return useMutation({
    mutationFn: (variantId: string) => deleteVariant(productId, variantId),
    onSuccess: invalidate,
  });
}

/**
 * Optimistic: the rows move as soon as the button is pressed, and the response (the product in
 * its saved order) replaces the guess. On failure (e.g. 400 because someone else added or removed
 * a variant meanwhile) the previous order comes back and the product is refetched.
 */
export function useReorderVariants(productId: string) {
  const queryClient = useQueryClient();
  const key = productKey(productId);
  return useMutation({
    mutationFn: (variantIds: string[]) =>
      reorderVariants(productId, variantIds),
    onMutate: async (variantIds) => {
      await queryClient.cancelQueries({ queryKey: key });
      const previous = queryClient.getQueryData<Product>(key);
      if (previous) {
        const byId = new Map(previous.variants.map((v) => [v.id, v]));
        queryClient.setQueryData<Product>(key, {
          ...previous,
          variants: variantIds.flatMap((id) => byId.get(id) ?? []),
        });
      }
      return { previous };
    },
    onSuccess: (product) => {
      queryClient.setQueryData(key, product);
      expectSiteBuild(queryClient);
    },
    onError: (_error, _ids, context) => {
      if (context?.previous) queryClient.setQueryData(key, context.previous);
      return queryClient.invalidateQueries({ queryKey: key });
    },
  });
}

/** Which step of an image upload is running, for the dialog to say. */
export type ImageUploadPhase = "idle" | "uploading" | "processing";

/**
 * The three-step upload: ask for an upload URL, PUT the file to Blob Storage, then confirm, when
 * the API checks and processes it (upright, metadata removed, resized). The response is the
 * product with its new image, so the detail query takes it as is.
 */
export function useUploadProductImage(productId: string) {
  const queryClient = useQueryClient();
  const [phase, setPhase] = useState<ImageUploadPhase>("idle");
  const mutation = useMutation({
    mutationFn: async ({ file, altText }: { file: File; altText: string }) => {
      setPhase("uploading");
      try {
        const upload = await createImageUpload(productId, {
          contentType: file.type,
          sizeBytes: file.size,
        });
        await uploadToBlobStorage(upload, file);
        setPhase("processing");
        return await attachImage(productId, {
          uploadId: upload.uploadId,
          ...(altText ? { altText } : {}),
        });
      } finally {
        setPhase("idle");
      }
    },
    onSuccess: (product) => {
      queryClient.setQueryData(productKey(productId), product);
      return invalidateList(queryClient);
    },
  });
  return { mutation, phase };
}

export function useUpdateImageAltText(productId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (altText: string) => updateImageAltText(productId, altText),
    onSuccess: (product) => {
      queryClient.setQueryData(productKey(productId), product);
      expectSiteBuild(queryClient);
    },
  });
}

/** The list shows thumbnails, so removing one refetches it too. */
export function useDeleteProductImage(productId: string) {
  const invalidate = useInvalidateProduct(productId);
  return useMutation({
    mutationFn: () => deleteImage(productId),
    onSuccess: invalidate,
  });
}
