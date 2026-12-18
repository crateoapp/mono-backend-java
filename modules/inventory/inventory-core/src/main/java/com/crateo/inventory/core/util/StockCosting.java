package com.crateo.inventory.core.util;

import static com.crateo.inventory.core.constant.product.ProductConstants.COST_SCALE;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_AVG_COST;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_ON_HAND;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_UNIT_COST;
import static com.crateo.inventory.core.constant.stock.StockConstants.MIN_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.NO_STOCK;

import com.crateo.platform.contracts.Guards;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The weighted-average cost sums, in {@code BigDecimal} with banker's rounding to the four places of
 * {@code DECIMAL(18,4)}; never {@code double}. Static, so the constraints are documentation and the {@code Guards}
 * checks enforce them.
 */
public final class StockCosting {

    /**
     * Not instantiable.
     */
    private StockCosting() {
    }

    /**
     * Returns the cost of one base unit when one pack of {@code baseQty} base units costs {@code packCost}.
     *
     * @param packCost the cost of one pack, in kobo
     * @param baseQty  the base units in the pack; 1 for the base unit
     * @return {@code packCost / baseQty}, to four places
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code packCost} is negative or {@code baseQty} is
     *                                                             below 1
     */
    public static BigDecimal perBaseUnit(@Min(MIN_AMOUNT) long packCost, @Min(MIN_QTY) long baseQty) {
        Guards.requireAtLeast(packCost, MIN_AMOUNT, FIELD_UNIT_COST);
        Guards.requireAtLeast(baseQty, MIN_QTY, FIELD_QTY);
        return BigDecimal.valueOf(packCost).divide(BigDecimal.valueOf(baseQty), COST_SCALE, RoundingMode.HALF_EVEN);
    }

    /**
     * Returns the average cost after {@code qty} more base units arrive at {@code unitCost}:
     * {@code (onHand × avgCost + qty × unitCost) ÷ (onHand + qty)}.
     *
     * @param onHand   the base units held, over every location, before
     * @param avgCost  the average cost of one base unit before, in kobo
     * @param qty      the base units arriving
     * @param unitCost the cost of one arriving base unit, in kobo
     * @return the new average, to four places
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code onHand} is negative, {@code qty} is below 1,
     *                                                             or a cost is null
     */
    public static BigDecimal blend(
            @Min(NO_STOCK) long onHand,
            @NotNull BigDecimal avgCost,
            @Min(MIN_QTY) long qty,
            @NotNull BigDecimal unitCost
    ) {
        Guards.requireAtLeast(onHand, NO_STOCK, FIELD_ON_HAND);
        Guards.requireNonNull(avgCost, FIELD_AVG_COST);
        Guards.requireAtLeast(qty, MIN_QTY, FIELD_QTY);
        Guards.requireNonNull(unitCost, FIELD_UNIT_COST);
        BigDecimal held = avgCost.multiply(BigDecimal.valueOf(onHand));
        BigDecimal arriving = unitCost.multiply(BigDecimal.valueOf(qty));
        BigDecimal total = BigDecimal.valueOf(onHand).add(BigDecimal.valueOf(qty));
        return held.add(arriving).divide(total, COST_SCALE, RoundingMode.HALF_EVEN);
    }
}
