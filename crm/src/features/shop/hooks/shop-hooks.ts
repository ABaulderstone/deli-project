import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { getOpeningHours, updateOpeningHours } from "../api/shop-api";

export const OPENING_HOURS_KEY = ["shop", "hours"] as const;

export function useOpeningHours() {
  return useQuery({ queryKey: OPENING_HOURS_KEY, queryFn: getOpeningHours });
}

/** The response is the saved week, so it replaces the cached one (no refetch needed). */
export function useUpdateOpeningHours() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: updateOpeningHours,
    onSuccess: (saved) => queryClient.setQueryData(OPENING_HOURS_KEY, saved),
  });
}
