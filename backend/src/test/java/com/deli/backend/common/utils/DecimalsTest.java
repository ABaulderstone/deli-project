package com.deli.backend.common.utils;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class DecimalsTest {

    @Test
    void toApiString_padsToTwoDecimals() {
        assertThat(Decimals.toApiString(new BigDecimal("12.5"))).isEqualTo("12.50");
        assertThat(Decimals.toApiString(new BigDecimal("7"))).isEqualTo("7.00");
    }

    @Test
    void toApiString_neverUsesScientificNotation() {
        assertThat(Decimals.toApiString(new BigDecimal("1E+3"))).isEqualTo("1000.00");
    }

    @Test
    void toApiString_null_returnsNull() {
        assertThat(Decimals.toApiString(null)).isNull();
    }
}
