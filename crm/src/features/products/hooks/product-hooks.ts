import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { createProduct, getProduct, getProducts } from "../api/product-api";
import { PRODUCTS_KEY, productKey } from "./query-keys";

export function useProducts() {
  return useQuery({ queryKey: PRODUCTS_KEY, queryFn: getProducts });
}

export function useProduct(id: string) {
  return useQuery({ queryKey: productKey(id), queryFn: () => getProduct(id) });
}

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
      return queryClient.invalidateQueries({
        queryKey: PRODUCTS_KEY,
        exact: true,
      });
    },
  });
}
