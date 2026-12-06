package com.deli.backend.storefront.dtos;

import com.deli.backend.product.entities.UnitOfMeasure;

/**
 * An active variant. {@code unitSize} is a 2-decimal string ("200.00") or {@code null}, with
 * {@code unitSizeUom} set exactly when it is. No prices: the client doesn't publish them, and
 * wholesale must never be public. See {@link PublicCatalog}.
 */
public record PublicVariant(String label, String unitSize, UnitOfMeasure unitSizeUom, int sortOrder) {
}
