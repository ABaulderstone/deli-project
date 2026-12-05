package com.deli.backend.product.dtos;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateVariantRequest(@NotBlank String label,
                BigDecimal unitSize,
                String unitSizeUom,
                @NotNull @DecimalMin("0.0") BigDecimal price,
                @NotNull @DecimalMin("0.0") BigDecimal wholesalePrice) {

}
