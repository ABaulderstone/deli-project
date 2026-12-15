import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  createCategory,
  deleteCategory,
  getCategories,
  updateCategory,
} from "../api/category-api";
import { PRODUCTS_KEY } from "../../products/hooks/query-keys";
import type { UpdateCategoryRequest } from "../types";
import { expectSiteBuild } from "../../site-build/hooks/query-keys";

export const CATEGORIES_KEY = ["categories"] as const;

export function useCategories() {
  return useQuery({ queryKey: CATEGORIES_KEY, queryFn: getCategories });
}

/**
 * Every write refetches the list: the server owns ordering and slug generation. Products are
 * refetched too, because product responses embed their category's name and active flag.
 */
function useInvalidateCategories() {
  const queryClient = useQueryClient();
  return () => {
    // every category write starts a website build too (the API asks for one)
    expectSiteBuild(queryClient);
    return Promise.all([
      queryClient.invalidateQueries({ queryKey: CATEGORIES_KEY }),
      queryClient.invalidateQueries({ queryKey: PRODUCTS_KEY }),
    ]);
  };
}

export function useCreateCategory() {
  const invalidate = useInvalidateCategories();
  return useMutation({ mutationFn: createCategory, onSuccess: invalidate });
}

export function useUpdateCategory() {
  const invalidate = useInvalidateCategories();
  return useMutation({
    mutationFn: ({
      id,
      request,
    }: {
      id: string;
      request: UpdateCategoryRequest;
    }) => updateCategory(id, request),
    onSuccess: invalidate,
  });
}

export function useDeleteCategory() {
  const invalidate = useInvalidateCategories();
  return useMutation({ mutationFn: deleteCategory, onSuccess: invalidate });
}
