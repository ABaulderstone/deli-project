package com.deli.backend.product.dtos;

import java.util.UUID;

import com.deli.backend.common.utils.Decimals;
import com.deli.backend.product.entities.ProductVariant;
import com.deli.backend.product.entities.UnitOfMeasure;

/**
 * Staff (CRM) view of a variant. Includes {@code wholesalePrice}, so it must never be used for
 * {@code /public/**}. Decimals are 2-decimal strings; {@code unitSize}, {@code price} and
 * {@code wholesalePrice} may be {@code null}.
 */
public record VariantResponse(UUID id, String label, String unitSize, UnitOfMeasure unitSizeUom, String price,
        String wholesalePrice, int sortOrder, boolean active) {

    public static VariantResponse from(ProductVariant variant) {
        return new VariantResponse(variant.getId(), variant.getLabel(), Decimals.toApiString(variant.getUnitSize()),
                variant.getUnitSizeUom(), Decimals.toApiString(variant.getPrice()),
                Decimals.toApiString(variant.getWholesalePrice()), variant.getSortOrder(), variant.isActive());
    }
}
