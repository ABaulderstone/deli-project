package com.deli.backend.product.dtos;

import java.math.BigDecimal;

import com.deli.backend.common.utils.TextNormalizer;
import com.deli.backend.common.validation.EnumName;
import com.deli.backend.product.entities.UnitOfMeasure;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Full replacement of a variant ({@code PUT}): every field is sent, and a {@code null} size, unit
 * or price clears it. That's why this is a PUT and not a PATCH: with PATCH semantics
 * ({@code null} = unchanged) a price could never be cleared. Same rules as
 * {@link CreateVariantRequest}, plus {@code active}. Sort order isn't here; it changes through
 * {@code PUT /products/{id}/variants/order}.
 */
@UnitSizePair
public record UpdateVariantRequest(
        @NotBlank @Size(max = 50) String label,
        @DecimalMin(value = "0", inclusive = false) @Digits(integer = 8, fraction = 2) BigDecimal unitSize,
        @EnumName(UnitOfMeasure.class) String unitSizeUom,
        @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal price,
        @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal wholesalePrice,
        @NotNull Boolean active) implements UnitSized {

    public UpdateVariantRequest {
        label = TextNormalizer.clean(label);
        unitSizeUom = TextNormalizer.clean(unitSizeUom);
    }

    public UnitOfMeasure unit() {
        return unitSizeUom == null ? null : UnitOfMeasure.valueOf(unitSizeUom);
    }
}
