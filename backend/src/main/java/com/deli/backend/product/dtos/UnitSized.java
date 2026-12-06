package com.deli.backend.product.dtos;

import java.math.BigDecimal;

/** A variant request carrying a size and its unit, checked together by {@link UnitSizePair}. */
public interface UnitSized {
    BigDecimal unitSize();

    String unitSizeUom();
}
