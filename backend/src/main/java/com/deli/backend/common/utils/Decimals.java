package com.deli.backend.common.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Formats decimals (money, measurements) for API responses: always a 2-decimal string such as
 * {@code "12.50"}, never a JSON number. See "Decimals in responses" in backend/CLAUDE.md.
 */
public final class Decimals {

    private Decimals() {
    }

    /** {@code null} stays {@code null}; anything else becomes a plain 2-decimal string. */
    public static String toApiString(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
