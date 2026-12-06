package com.deli.backend.product.dtos;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * The product's variant ids in their new order. Must list every one of the product's variants
 * exactly once, so a reorder based on a stale list (a variant added or deleted meanwhile) is
 * rejected instead of half-applied.
 */
public record ReorderVariantsRequest(@NotEmpty List<@NotNull UUID> variantIds) {
}
