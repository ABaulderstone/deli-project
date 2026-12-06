package com.deli.backend.product.dtos;

import java.math.BigDecimal;

import com.deli.backend.common.utils.TextNormalizer;
import com.deli.backend.common.validation.EnumName;
import com.deli.backend.product.entities.ProductVariant;
import com.deli.backend.product.entities.UnitOfMeasure;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * A new variant: one row of a {@link CreateProductRequest}, or the body of
 * {@code POST /products/{id}/variants} (new variants start active). Money and sizes allow at most 2 decimal places
 * ({@code DECIMAL(10,2)}): without {@code @Digits}, SQL Server would quietly round {@code 1.999}.
 * Both prices are optional and independent (prices aren't published to the storefront; see V6).
 * A wholesale price above the retail price is allowed (the CRM only warns about it).
 */
@UnitSizePair
public record CreateVariantRequest(
        @NotBlank @Size(max = 50) String label,
        @DecimalMin(value = "0", inclusive = false) @Digits(integer = 8, fraction = 2) BigDecimal unitSize,
        @EnumName(UnitOfMeasure.class) String unitSizeUom,
        @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal price,
        @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal wholesalePrice) implements UnitSized {

    public CreateVariantRequest {
        label = TextNormalizer.clean(label);
        unitSizeUom = TextNormalizer.clean(unitSizeUom);
    }

    /** Builds an unsaved variant; the caller sets its product and sort order. */
    public static ProductVariant toEntity(CreateVariantRequest data) {
        ProductVariant variant = new ProductVariant();
        variant.setLabel(data.label());
        variant.setUnitSize(data.unitSize());
        variant.setUnitSizeUom(data.unitSizeUom() == null ? null : UnitOfMeasure.valueOf(data.unitSizeUom()));
        variant.setPrice(data.price());
        variant.setWholesalePrice(data.wholesalePrice());
        return variant;
    }
}
