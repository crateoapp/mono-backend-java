package com.crateo.order.core.util;

import static com.crateo.order.core.OrderTestFixtures.NET_MINOR;
import static com.crateo.order.core.OrderTestFixtures.QUANTITY;
import static com.crateo.order.core.OrderTestFixtures.UNIT_BASE_QTY;
import static com.crateo.order.core.OrderTestFixtures.VAT_MINOR;
import static com.crateo.order.core.OrderTestFixtures.assertFailsWith;
import static com.crateo.order.core.OrderTestFixtures.resolvedLine;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_QUANTITY;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_UNIT_COST_MINOR;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.order.core.model.LineAmounts;
import com.crateo.order.core.model.PurchaseOrderLineInput;
import com.crateo.order.core.model.ResolvedLine;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tax.VatClass;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Unit tests for {@code PurchaseOrderPricing}: base quantity, net, VAT per class with half-even rounding to the kobo,
 * and the overflow guard.
 */
class PurchaseOrderPricingTest {

    private static final int LINE_NO = 3;
    private static final long ODD_COST = 1L;
    private static final long ODD_QUANTITY = 5L;
    /** 7.5% of 5 kobo is 0.375, which rounds to 0. */
    private static final long ROUNDS_DOWN_VAT = 0L;
    private static final long HALF_COST = 2L;
    private static final long HALF_QUANTITY = 10L;
    /** 7.5% of 20 kobo is exactly 1.5, which half-even rounds to 2. */
    private static final long HALF_EVEN_UP_VAT = 2L;
    private static final long OTHER_HALF_COST = 6L;
    /** 7.5% of 60 kobo is exactly 4.5, which half-even rounds to 4. */
    private static final long HALF_EVEN_DOWN_VAT = 4L;
    private static final long HUGE_BASE_QTY = Long.MAX_VALUE;

    /**
     * Verifies a standard-rated line gets 7.5% VAT on its net amount, and its base quantity is the quantity times the
     * unit's base quantity.
     */
    @Test
    void pricesAStandardRatedLine() {
        LineAmounts amounts = PurchaseOrderPricing.price(resolvedLine(VatClass.STANDARD), LINE_NO);

        assertThat(amounts.baseQuantity()).isEqualTo(QUANTITY * UNIT_BASE_QTY);
        assertThat(amounts.netMinor()).isEqualTo(NET_MINOR);
        assertThat(amounts.vatMinor()).isEqualTo(VAT_MINOR);
        assertThat(amounts.totalMinor()).isEqualTo(NET_MINOR + VAT_MINOR);
    }

    /**
     * Verifies zero-rated and exempt lines carry no VAT.
     *
     * @param vatClass a class without VAT
     */
    @ParameterizedTest
    @EnumSource(value = VatClass.class, names = {"ZERO_RATED", "EXEMPT"})
    void chargesNoVatOnZeroRatedOrExempt(VatClass vatClass) {
        LineAmounts amounts = PurchaseOrderPricing.price(resolvedLine(vatClass), LINE_NO);

        assertThat(amounts.vatMinor()).isZero();
        assertThat(amounts.totalMinor()).isEqualTo(NET_MINOR);
    }

    /**
     * Verifies VAT is rounded half-even to the kobo: below half rounds down, an exact half goes to the even kobo,
     * both up and down.
     */
    @Test
    void roundsVatHalfEven() {
        assertThat(vatOf(ODD_COST, ODD_QUANTITY)).isEqualTo(ROUNDS_DOWN_VAT);
        assertThat(vatOf(HALF_COST, HALF_QUANTITY)).isEqualTo(HALF_EVEN_UP_VAT);
        assertThat(vatOf(OTHER_HALF_COST, HALF_QUANTITY)).isEqualTo(HALF_EVEN_DOWN_VAT);
    }

    /**
     * Verifies a quantity times base quantity that overflows a long is refused as {@code COMMON_VALIDATION_FAILED}.
     */
    @Test
    void refusesABaseQuantityOverflow() {
        ResolvedLine line = new ResolvedLine(new PurchaseOrderLineInput(Ids.newId(), Ids.newId(), MAX_QUANTITY,
                ODD_COST, null), "sku", "name", "unit", HUGE_BASE_QTY, VatClass.STANDARD);

        assertFailsWith(() -> PurchaseOrderPricing.price(line, LINE_NO), CommonErrorCode.VALIDATION_FAILED);
    }

    /**
     * Verifies the largest allowed quantity at the largest allowed cost still fits in a long.
     */
    @Test
    void pricesTheLargestAllowedLine() {
        ResolvedLine line = new ResolvedLine(new PurchaseOrderLineInput(Ids.newId(), Ids.newId(), MAX_QUANTITY,
                MAX_UNIT_COST_MINOR, null), "sku", "name", "unit", 1L, VatClass.STANDARD);

        LineAmounts amounts = PurchaseOrderPricing.price(line, LINE_NO);

        assertThat(amounts.netMinor()).isEqualTo(Math.multiplyExact(MAX_QUANTITY, MAX_UNIT_COST_MINOR));
    }

    /**
     * Prices a standard-rated line of {@code quantity} at {@code cost} and returns its VAT.
     *
     * @param cost     kobo per unit
     * @param quantity the quantity
     * @return the VAT in kobo
     */
    private static long vatOf(long cost, long quantity) {
        ResolvedLine line = new ResolvedLine(new PurchaseOrderLineInput(Ids.newId(), Ids.newId(), quantity, cost,
                null), "sku", "name", "unit", 1L, VatClass.STANDARD);
        return PurchaseOrderPricing.price(line, LINE_NO).vatMinor();
    }
}
