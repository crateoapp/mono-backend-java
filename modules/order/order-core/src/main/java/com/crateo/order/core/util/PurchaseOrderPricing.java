package com.crateo.order.core.util;

import static com.crateo.order.core.constant.PurchaseOrderConstants.DETAIL_AMOUNT_TOO_LARGE;
import static com.crateo.order.core.constant.PurchaseOrderConstants.KOBO_SCALE;
import static com.crateo.platform.contracts.tax.TaxConstants.BASIS_POINTS_PER_WHOLE;

import com.crateo.order.core.model.LineAmounts;
import com.crateo.order.core.model.ResolvedLine;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The money arithmetic of a purchase order line: base quantity, net, and VAT rounded half-even to the kobo. Exact
 * {@code long} and {@code BigDecimal} arithmetic, never floating point. Static, so it is not a bean.
 */
public final class PurchaseOrderPricing {

    private static final BigDecimal WHOLE = BigDecimal.valueOf(BASIS_POINTS_PER_WHOLE);

    /**
     * Not instantiable.
     */
    private PurchaseOrderPricing() {
    }

    /**
     * Prices {@code line}: its base quantity, its net amount and the VAT on it. O(1).
     *
     * @param line   the resolved line
     * @param lineNo the line's position, for the error message
     * @return the amounts
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when the quantity or the amount overflows a long
     */
    public static LineAmounts price(ResolvedLine line, int lineNo) {
        try {
            long quantity = line.line().quantity();
            long baseQuantity = Math.multiplyExact(quantity, line.unitBaseQty());
            long netMinor = Math.multiplyExact(quantity, line.line().unitCostMinor());
            return new LineAmounts(baseQuantity, netMinor, vatOn(netMinor, line.vatClass().rateBasisPoints()));
        } catch (ArithmeticException e) {
            throw new CrateoException(CommonErrorCode.VALIDATION_FAILED, String.format(DETAIL_AMOUNT_TOO_LARGE,
                    lineNo), e);
        }
    }

    /**
     * Returns the VAT on {@code netMinor} at {@code rateBasisPoints}, rounded half-even to the kobo.
     *
     * @param netMinor        the net amount in kobo
     * @param rateBasisPoints the rate in basis points
     * @return the VAT in kobo
     */
    private static long vatOn(long netMinor, int rateBasisPoints) {
        return BigDecimal.valueOf(netMinor)
                .multiply(BigDecimal.valueOf(rateBasisPoints))
                .divide(WHOLE, KOBO_SCALE, RoundingMode.HALF_EVEN)
                .longValueExact();
    }
}
