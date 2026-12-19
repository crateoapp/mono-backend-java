package com.crateo.order.core.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code LineAmounts}: the total is net plus VAT and refuses to overflow.
 */
class LineAmountsTest {

    private static final long BASE_QUANTITY = 400L;
    private static final long NET = 2_000L;
    private static final long VAT = 150L;

    /**
     * Verifies the total is the net plus the VAT.
     */
    @Test
    void totalsNetAndVat() {
        assertThat(new LineAmounts(BASE_QUANTITY, NET, VAT).totalMinor()).isEqualTo(NET + VAT);
    }

    /**
     * Verifies a total that overflows a long throws instead of wrapping.
     */
    @Test
    void refusesAnOverflowingTotal() {
        assertThatThrownBy(() -> new LineAmounts(BASE_QUANTITY, Long.MAX_VALUE, VAT).totalMinor())
                .isInstanceOf(ArithmeticException.class);
    }
}
