package com.crateo.inventory.core.util;

import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_AVG_COST;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_ON_HAND;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_UNIT_COST;
import static com.crateo.inventory.core.constant.stock.StockConstants.MIN_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.NO_STOCK;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StockCosting}: the cost of a base unit from a pack and the weighted average, with banker's
 * rounding to four places.
 */
class StockCostingTest {

    private static final long PACK_COST = 600_000L;
    private static final long PACK_QTY = 24L;
    private static final BigDecimal COST_PER_BASE_UNIT = new BigDecimal("25000.0000");
    private static final BigDecimal THIRD = new BigDecimal("0.3333");
    private static final BigDecimal TIE_DOWN = new BigDecimal("0.0312");
    private static final BigDecimal TIE_UP = new BigDecimal("0.0938");

    /**
     * Verifies a pack's cost is divided by its base units to four places, a base unit costs what it was given, and a
     * tie at the fifth place goes to the even fourth.
     */
    @Test
    void perBaseUnitDividesWithBankersRounding() {
        assertThat(StockCosting.perBaseUnit(PACK_COST, PACK_QTY)).isEqualTo(COST_PER_BASE_UNIT);
        assertThat(StockCosting.perBaseUnit(1L, 3L)).isEqualTo(THIRD);
        assertThat(StockCosting.perBaseUnit(1L, 32L)).isEqualTo(TIE_DOWN);
        assertThat(StockCosting.perBaseUnit(3L, 32L)).isEqualTo(TIE_UP);
    }

    /**
     * Verifies a negative pack cost and a pack of less than one base unit are rejected naming the field.
     */
    @Test
    void perBaseUnitRejectsInvalidArguments() {
        assertValidationFailure(() -> StockCosting.perBaseUnit(MIN_AMOUNT - 1, PACK_QTY),
                String.format(MSG_AT_LEAST, FIELD_UNIT_COST, MIN_AMOUNT, MIN_AMOUNT - 1));
        assertValidationFailure(() -> StockCosting.perBaseUnit(PACK_COST, MIN_QTY - 1),
                String.format(MSG_AT_LEAST, FIELD_QTY, MIN_QTY, MIN_QTY - 1));
    }

    /**
     * Verifies arriving stock with nothing held takes the arriving cost, and with stock held averages by quantity.
     */
    @Test
    void blendWeightsByQuantity() {
        assertThat(StockCosting.blend(NO_STOCK, new BigDecimal("999.0000"), 5L, new BigDecimal("200.0000")))
                .isEqualTo(new BigDecimal("200.0000"));
        assertThat(StockCosting.blend(10L, new BigDecimal("100.0000"), 30L, new BigDecimal("200.0000")))
                .isEqualTo(new BigDecimal("175.0000"));
    }

    /**
     * Verifies a tie at the fifth place goes to the even fourth, not always up.
     */
    @Test
    void blendRoundsHalfToEven() {
        assertThat(StockCosting.blend(1L, new BigDecimal("0.0002"), 1L, new BigDecimal("0.0003")))
                .isEqualTo(new BigDecimal("0.0002"));
        assertThat(StockCosting.blend(1L, new BigDecimal("0.0001"), 1L, new BigDecimal("0.0002")))
                .isEqualTo(new BigDecimal("0.0002"));
    }

    /**
     * Verifies a negative on-hand, a missing cost, or a quantity below one is rejected naming the field.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void blendRejectsInvalidArguments() {
        assertValidationFailure(() -> StockCosting.blend(NO_STOCK - 1, BigDecimal.ONE, 1L, BigDecimal.ONE),
                String.format(MSG_AT_LEAST, FIELD_ON_HAND, NO_STOCK, NO_STOCK - 1));
        assertValidationFailure(() -> StockCosting.blend(NO_STOCK, null, 1L, BigDecimal.ONE),
                String.format(MSG_REQUIRED, FIELD_AVG_COST));
        assertValidationFailure(() -> StockCosting.blend(NO_STOCK, BigDecimal.ONE, MIN_QTY - 1, BigDecimal.ONE),
                String.format(MSG_AT_LEAST, FIELD_QTY, MIN_QTY, MIN_QTY - 1));
        assertValidationFailure(() -> StockCosting.blend(NO_STOCK, BigDecimal.ONE, 1L, null),
                String.format(MSG_REQUIRED, FIELD_UNIT_COST));
    }
}
